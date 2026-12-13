# Nexos (NX) — package catalogue

Status: draft catalogue. No real-money checkout is active.

## Proposed packages

| Package | Nexos | Bonus |
|---|---:|---:|
| Starter | 100 NX | — |
| Plus | 550 NX | 50 NX |
| Pro | 1,200 NX | 200 NX |
| Ultra | 2,600 NX | 600 NX |
| Mega | 7,000 NX | 2,000 NX |

The bonus is included in the displayed total and must be credited only after a verified payment.

## Price status

Display currency: **USD (US dollars)**. Actual package prices remain **TBD** until the seller, payment provider, taxes, refund terms, and payout eligibility are confirmed. Do not guess or publish prices before those details are approved. Do not display a purchasable price or enable a checkout button while these details are unresolved.

## Purchase rules

- Show the exact package total, price, currency, seller identity, and applicable taxes before checkout.
- Use a provider-hosted checkout. Nexora must never collect or store card numbers or CVV.
- Credit Nexos only after a valid, signed server-side payment confirmation.
- Make fulfillment idempotent: one successful payment can credit a package only once.
- Record the payment reference, account, package, amount, currency, and fulfillment state without storing payment-card data.
- Handle refunds, disputes, chargebacks, failed payments, and duplicate webhooks.
- Nexos are virtual game currency. They are not cash, cannot be redeemed for cash, and are not transferable unless separately reviewed and explicitly supported.
- Keep all provider secrets on the server. Never put secret keys in the 3DS application or public repository.

## Launch gate

The shop may be shown as **Coming soon** until a payment provider has approved the business model and a secure backend is deployed. Never simulate a successful purchase.
