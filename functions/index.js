const crypto = require("crypto");
const { onCall, onRequest, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

initializeApp();
const DATABASE_ID = "ai-studio-android-expogame-6bc5a169-f30e-45d2-a846-33f2164d7484";
const db = getFirestore(DATABASE_ID);

function isValidDocId(id) {
  return typeof id === "string" && id.length >= 1 && id.length <= 128 && /^[a-zA-Z0-9_-]+$/.test(id);
}

function safeNonNegNumber(val) {
  const n = Number(val);
  return Number.isFinite(n) && n >= 0 ? n : 0;
}

function timingSafeSecretEqual(provided, expected) {
  if (typeof provided !== "string" || typeof expected !== "string" || !expected) {
    return false;
  }
  const a = Buffer.from(provided, "utf8");
  const b = Buffer.from(expected, "utf8");
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

async function assertAdminPermission(uid, moduleName, action) {
  const adminSnap = await db.collection("admins").doc(uid).get();
  if (!adminSnap.exists) {
    throw new HttpsError("permission-denied", "Admin privileges required.");
  }
  const { roleId } = adminSnap.data() || {};
  if (roleId === "super_admin") return;
  if (!roleId || !isValidDocId(roleId)) {
    throw new HttpsError("permission-denied", "Invalid admin role.");
  }
  const roleSnap = await db.collection("roles").doc(roleId).get();
  const perms = roleSnap.data()?.permissions || {};
  if (!perms[moduleName]?.[action]) {
    throw new HttpsError("permission-denied", `Missing ${moduleName}.${action} permission.`);
  }
}

exports.joinMatch = onCall(async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Login required.");
  const uid = request.auth.uid;
  const { matchId, inGameName, inGameUid, teamMembers = [], teamName = "" } = request.data || {};
  if (!isValidDocId(matchId)) {
    throw new HttpsError("invalid-argument", "Valid matchId is required.");
  }
  const cleanIgn = typeof inGameName === "string" ? inGameName.trim().slice(0, 60) : "";
  const cleanUid = typeof inGameUid === "string" ? inGameUid.trim().slice(0, 60) : "";
  if (!cleanIgn || !cleanUid) {
    throw new HttpsError("invalid-argument", "inGameName and inGameUid are required.");
  }
  const cleanMembers = Array.isArray(teamMembers)
    ? teamMembers.filter((m) => typeof m === "string" && m.trim()).map((m) => m.trim().slice(0, 60)).slice(0, 6)
    : [];
  const cleanTeamName = typeof teamName === "string" ? teamName.trim().slice(0, 80) : "";

  return await db.runTransaction(async (tx) => {
    const matchRef = db.collection("matches").doc(matchId);
    const walletRef = db.collection("wallets").doc(uid);
    const partRef = matchRef.collection("participants").doc(uid);
    const userRef = db.collection("users").doc(uid);

    const [matchSnap, walletSnap, partSnap, userSnap] = await Promise.all([
      tx.get(matchRef),
      tx.get(walletRef),
      tx.get(partRef),
      tx.get(userRef),
    ]);

    if (!matchSnap.exists) throw new HttpsError("not-found", "Match not found.");
    if (partSnap.exists) throw new HttpsError("already-exists", "Already joined this match.");

    const user = userSnap.data() || {};
    if (user.banned === true) {
      throw new HttpsError("permission-denied", "Your account is suspended.");
    }

    const match = matchSnap.data() || {};
    if (match.status !== "UPCOMING") throw new HttpsError("failed-precondition", "Match is not open.");
    const scheduledAtMillis = Number(match.scheduledAtMillis || 0);
    if (scheduledAtMillis > 0 && Date.now() >= scheduledAtMillis) {
      throw new HttpsError("failed-precondition", "Match has already started. Joining is closed.");
    }
    const joinedCount = safeNonNegNumber(match.joinedCount);
    const maxPlayers = safeNonNegNumber(match.maxPlayers);
    if (joinedCount >= maxPlayers) throw new HttpsError("resource-exhausted", "Match slots are full.");

    const entryFee = safeNonNegNumber(match.entryFee);
    const wallet = walletSnap.exists ? walletSnap.data() || {} : {};
    const curDeposit = safeNonNegNumber(wallet.depositBalance);
    const curWinning = safeNonNegNumber(wallet.winningBalance);
    const totalBalance = curDeposit + curWinning;
    if (totalBalance < entryFee) {
      throw new HttpsError("failed-precondition", "Insufficient wallet balance.");
    }

    const fromDeposit = Math.min(curDeposit, entryFee);
    const newDeposit = Math.max(0, curDeposit - fromDeposit);
    const newWinning = Math.max(0, curWinning - (entryFee - fromDeposit));
    const balanceAfter = newDeposit + newWinning;
    const now = FieldValue.serverTimestamp();

    tx.set(
      walletRef,
      { userId: uid, depositBalance: newDeposit, winningBalance: newWinning, updatedAt: now },
      { merge: true }
    );
    tx.update(matchRef, { joinedCount: FieldValue.increment(1), updatedAt: now });
    tx.set(partRef, {
      userId: uid,
      matchId,
      username: user.username || "Player",
      playerCode: user.playerCode || "",
      inGameName: cleanIgn,
      inGameUid: cleanUid,
      teamMembers: cleanMembers,
      teamName: cleanTeamName,
      kills: 0,
      position: 0,
      winningAmount: 0,
      paidEntryFee: entryFee,
      joinedAt: now,
      updatedAt: now,
    });
    tx.set(userRef.collection("myMatches").doc(matchId), {
      userId: uid,
      matchId,
      matchNumber: match.matchNumber || matchId,
      title: match.title || "Match",
      gameName: match.gameName || "",
      modeName: match.modeName || "",
      scheduledAtMillis,
      entryFee,
      prizePool: safeNonNegNumber(match.prizePool),
      status: match.status,
      inGameName: cleanIgn,
      joinedAt: now,
    });
    if (entryFee > 0) {
      tx.set(db.collection("transactions").doc(), {
        userId: uid,
        type: "ENTRY_FEE",
        amount: -entryFee,
        balanceAfter,
        referenceId: matchId,
        description: `Joined match #${match.matchNumber || matchId}`,
        createdAt: now,
      });
    }
    return { success: true, balanceAfter };
  });
});

exports.cancelMatchWithRefund = onCall(async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Login required.");
  await assertAdminPermission(request.auth.uid, "matches", "edit");
  const { matchId, reason = "Cancelled by admin" } = request.data || {};
  if (!isValidDocId(matchId)) {
    throw new HttpsError("invalid-argument", "Valid matchId is required.");
  }
  const safeReason = typeof reason === "string" ? reason.trim().slice(0, 120) : "Cancelled by admin";

  const matchRef = db.collection("matches").doc(matchId);
  const partsSnap = await matchRef.collection("participants").get();

  const refundedCount = await db.runTransaction(async (tx) => {
    const matchSnap = await tx.get(matchRef);
    if (!matchSnap.exists) throw new HttpsError("not-found", "Match not found.");
    const match = matchSnap.data() || {};
    // Idempotency guard: prevent double refunds if cancelMatchWithRefund is retried
    if (match.status === "CANCELLED") {
      return 0;
    }

    const walletRefs = partsSnap.docs.map((d) => db.collection("wallets").doc(d.data().userId));
    const walletSnaps = walletRefs.length > 0 ? await Promise.all(walletRefs.map((r) => tx.get(r))) : [];
    const now = FieldValue.serverTimestamp();

    tx.update(matchRef, { status: "CANCELLED", updatedAt: now });

    let count = 0;
    partsSnap.docs.forEach((partDoc, idx) => {
      const p = partDoc.data() || {};
      const fee = safeNonNegNumber(p.paidEntryFee);
      if (fee > 0 && isValidDocId(p.userId)) {
        const wData = walletSnaps[idx]?.exists ? walletSnaps[idx].data() || {} : {};
        const newDeposit = safeNonNegNumber(wData.depositBalance) + fee;
        const curWinning = safeNonNegNumber(wData.winningBalance);
        const walletRef = walletRefs[idx];
        tx.set(
          walletRef,
          { userId: p.userId, depositBalance: newDeposit, winningBalance: curWinning, updatedAt: now },
          { merge: true }
        );
        tx.set(db.collection("transactions").doc(), {
          userId: p.userId,
          type: "REFUND",
          amount: fee,
          balanceAfter: newDeposit + curWinning,
          referenceId: matchId,
          description: `Refund for cancelled match (${safeReason})`,
          createdAt: now,
        });
        count += 1;
      }
      if (isValidDocId(p.userId)) {
        tx.set(
          db.collection("users").doc(p.userId).collection("myMatches").doc(matchId),
          { status: "CANCELLED" },
          { merge: true }
        );
      }
    });
    return count;
  });
  return { refundedCount };
});

exports.paymentGatewayWebhook = onRequest(async (req, res) => {
  if (req.method !== "POST") return res.status(405).send("Method Not Allowed");

  const expectedSecret = process.env.PAYMENT_WEBHOOK_SECRET || "";
  if (!expectedSecret) {
    return res.status(503).json({ error: "Webhook secret is not configured." });
  }
  const providedSecret = req.get("x-webhook-secret") || "";
  if (!timingSafeSecretEqual(providedSecret, expectedSecret)) {
    return res.status(401).json({ error: "Unauthorized webhook request." });
  }

  const { invoiceNumber, trxId, status } = req.body || {};
  if (typeof invoiceNumber !== "string" || typeof trxId !== "string" || !invoiceNumber.trim() || !trxId.trim()) {
    return res.status(400).json({ error: "Missing invoiceNumber or trxId" });
  }
  const cleanInvoice = invoiceNumber.trim().slice(0, 40);
  const cleanTrxId = trxId.trim().slice(0, 64);

  const depSnap = await db.collection("deposits").where("invoiceNumber", "==", cleanInvoice).limit(1).get();
  if (depSnap.empty) return res.status(404).json({ error: "Invoice not found" });
  const depRef = depSnap.docs[0].ref;

  await db.runTransaction(async (tx) => {
    const freshDep = await tx.get(depRef);
    const dep = freshDep.data() || {};
    if (dep.status !== "PENDING") return; // Idempotent guard
    const amount = safeNonNegNumber(dep.amount);
    if (amount <= 0 || !isValidDocId(dep.userId)) return;

    const now = FieldValue.serverTimestamp();
    if (status === "COMPLETED") {
      const walletRef = db.collection("wallets").doc(dep.userId);
      const walletSnap = await tx.get(walletRef);
      const wData = walletSnap.exists ? walletSnap.data() || {} : {};
      const newDeposit = safeNonNegNumber(wData.depositBalance) + amount;
      const curWinning = safeNonNegNumber(wData.winningBalance);

      tx.update(depRef, { status: "APPROVED", trxId: cleanTrxId, updatedAt: now });
      tx.set(
        walletRef,
        { userId: dep.userId, depositBalance: newDeposit, winningBalance: curWinning, updatedAt: now },
        { merge: true }
      );
      tx.set(db.collection("transactions").doc(), {
        userId: dep.userId,
        type: "DEPOSIT",
        amount,
        balanceAfter: newDeposit + curWinning,
        referenceId: freshDep.id,
        description: `Gateway deposit (${cleanInvoice})`,
        createdAt: now,
      });
    } else {
      tx.update(depRef, { status: "REJECTED", updatedAt: now });
    }
  });
  return res.json({ ok: true });
});
