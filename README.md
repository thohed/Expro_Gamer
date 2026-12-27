# Expo Gamer — Bangladesh Esports Tournament & Custom Room Platform

Expo Gamer is a full-featured esports tournament & custom room platform built with **Kotlin**, **Jetpack Compose (Material 3)**, **Firebase Auth (Google Sign-In via Credential Manager)**, **Cloud Firestore**, and **Cloud Functions**.

## Key Features
- **Bilingual UI (Bangla / English) & Dark/Light Theme**: Deep navy dark mode by default (`#0B1120` / `#111827`), `#FFC107` amber accents, yellow→teal→blue CTAs, and Inter + Hind Siliguri bundled fonts.
- **Dynamic Games & Modes**: Free Fire (`BR`, `CS`, `LW`, `Lost to Win`, `Special Mode`, `Free Match`), PUBG Mobile / BGMI, eFootball (`1v1` with room code exchange, screenshot upload via Android Photo Picker, and Staff dispute queue), and Custom Games.
- **Zero-Trust Room Credential Vault**: Room ID & Password are stored in `/matches/{matchId}/roomSecrets/credentials` and enforced by Firestore Security Rules so only joined participants can read them once `released == true` or within 5 minutes of match start.
- **BDT Wallet, Add Money & Withdrawals**:
  - 3-Step Add Money flow (`Amount` → `Method` → `Payment`) supporting bKash, Nagad, Rocket, and Upay (`Gateway` and `Send Money` with global duplicate-TrxID protection).
  - Withdrawal workflow with daily limit tracking and automatic refunds on rejection or match cancellation.
- **Super Admin / Admin / Staff Panel with Dynamic RBAC**:
  - Granular `View / Create / Edit / Delete / Approve` permission matrix across 19 modules.
  - Bootstrap Super Admin (`emonislam79799@gmail.com`), custom roles, match creation & bulk scheduling (every 30 min), room credential release, results/kills entry with auto prize payout, deposit/withdrawal approvals, player ban & balance adjustment, content management, and immutable audit logs.

## Backend Deployment
1. **Firestore Security Rules**: `firebase deploy --only firestore:rules` (using `firebase.json` targeting database `ai-studio-android-expogame-6bc5a169-f30e-45d2-a846-33f2164d7484`).
2. **Cloud Functions**:
   ```bash
   cd functions && npm install && firebase deploy --only functions
   ```
3. **Security Rule Tests**:
   ```bash
   node --test firestore.test.js
   ```
