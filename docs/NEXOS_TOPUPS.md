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

## Implementation status
Specification only. No live checkout, card collection, payment processing, or Nexos crediting is implemented. Do not simulate a real purchase.
