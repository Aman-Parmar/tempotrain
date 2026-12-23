# Billing products — create in Play Console

Play Console > Monetize > Products. Billing Library 8.0.0 in code.
Prices below are US base prices; let Play localize, and the app displays
Play's formatted price at runtime (fallbacks only if Play is unreachable).

| Product ID | Type | Price | Notes |
|---|---|---|---|
| `tempotrain_pro_monthly` | Subscription, monthly base plan | $5.99/mo | No trial |
| `tempotrain_pro_annual` | Subscription, yearly base plan | $34.99/yr | Add **7-day free trial** offer (introductory offer on the annual base plan) |
| `tempotrain_pro_lifetime` | One-time product (in-app) | $69.99 | Non-consumable; do not consume |

Rules honored in code/UI:
- Free core loop first; no hard paywall before first value; no weekly plans.
- Restore purchases button (re-queries Play); purchases acknowledged in code.
- Pending purchases enabled (cash/prepaid); Pro unlocks on PURCHASED.
- Grace period: Pro stays on while Play reports the subscription entitled;
  account hold/expiry turns Pro off without touching local data, history, or
  export (always free).
- Manage/cancel via Google Play; paywall copy says so.
- For review: add reviewer/license-tester emails under Play Console >
  Settings > License testing so Pro can be tested without charge.
