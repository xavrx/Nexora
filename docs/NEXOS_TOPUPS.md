# Nexora Nexos Top-Ups

## Goal
Let players optionally buy Nexos (NX) using real money through a compliant, approved payment provider.

## Player experience
1. Open the Nexos Shop.
2. See each package's exact price, currency, and Nexos amount before paying.
3. Continue to a provider-hosted checkout.
4. Return to Nexora after the provider confirms payment.
5. Credit the purchased Nexos exactly once and show a receipt/reference.

## Payment and privacy rules
- Nexora must never collect, display, log, or store full card numbers, CVV, or payment credentials.
- Card details are entered only in the payment provider's secure checkout.
- The payment provider verifies and processes the transaction.
- Never credit Nexos based only on a client-side success screen; verify signed provider webhooks on a trusted backend and make fulfillment idempotent.
- Never disguise the seller or payment recipient. Show the legal seller, price, currency, package contents, refund/support terms, and applicable taxes before purchase.
- Payouts go only to a verified payout destination owned by the disclosed seller, subject to provider rules. A payout destination may be a bank account; do not promise card payouts until the provider confirms that option.
- Keep payment secrets on the server, never in the public repository or CIA.
- Add refund, chargeback, fraud, age/consent, tax, and customer-support handling before launch.

## Nexos rules
- Nexos are virtual game currency for use inside Nexora only.
- Nexos are not cash, are not redeemable for money, and cannot be transferred between players unless a separately reviewed feature is approved.
- Show clear package prices and amounts; do not use misleading purchase prompts.

## Provider approval
Do not assume a provider supports selling in-game currency. Obtain written confirmation for Nexora's exact business model, country, platform, payout method, and virtual-currency use before enabling live payments. Stripe's published restricted-business rules specifically flag in-game currency unless the seller operates the virtual world, so eligibility must be checked rather than assumed.

## Nexora's approved sales setup

- Sales channel: the official Nexora website, optimized for mobile phones. The 2DS application will display the NX balance and purchased currency; it will not collect card details.
- Seller model: the project owner sells as an individual, using their own accurately verified seller/payment account. The checkout and receipt must identify the actual legal seller; do not present Nexora as a registered company unless one exists.
- Display currency: USD.
- Delivery: after the backend verifies the provider's signed payment notification, credit the exact package to the player's Nexora account once. Store provider transaction ID, player account ID, package ID, amount, currency, status, and timestamps in a protected transaction ledger. Never store card credentials.
- Website flow: player signs in → chooses a package → reviews total price and seller/refund information → provider-hosted checkout → server verifies webhook → ledger records paid order → NX wallet is credited → player sees confirmation and receipt.
- Failure handling: pending, failed, cancelled, refunded, disputed, and chargeback states must be represented. Duplicate webhooks must not duplicate currency. Refund/chargeback policy must define whether unspent NX are reversed and how already-spent NX are handled.
- Security: use HTTPS, server-side secrets, signed webhook verification, idempotency keys, rate limits, audit logs, least-privilege database access, and no payment secrets in the GitHub repository or CIA.

## Provider and country eligibility gate

PayPal is only a candidate to ask, not an approved provider. PayPal's current Acceptable Use Policy lists virtual in-game currencies under activities requiring pre-approval. Its country feature table lists Panama as supporting receipt and withdrawal, but that alone does not approve Nexora's sale of NX. Obtain written approval for this exact product, individual-seller setup, Panama, checkout flow, and payout destination before connecting it. See [PayPal Acceptable Use Policy](https://www.paypal.com/us/legalhub/paypal/acceptableuse-full) and [PayPal supported countries and features](https://developer.paypal.com/payouts/supported-features). The provider must also confirm whether an individual account is eligible for commercial sales of this type.

## Implementation status
Specification only. No live checkout, card collection, payment processing, or Nexos crediting is implemented. Do not simulate a real purchase.
