---
title: "Reservation"
linkTitle: "Reservation"
weight: 2
date: 2020-11-26
description: >
  Compatible Application Events for the "Reservation" entity
---
### Reservation confirmed
`RESERVATION_CONFIRMED`

Fired **asynchronously** once a reservation has been confirmed.
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>reservation</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/TicketReservation.java" target="_blank" rel="noopener"><code>TicketReservation</code></a></td>
                <td>Details about the reservation</td>
            </tr>
            <tr>
                <td><code>billingDetails</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/BillingDetails.java" target="_blank" rel="noopener"><code>BillingDetails</code></a></td>
                <td>Billing info for the reservation</td>
            </tr>
            <tr>
                <td><code>organization</code></td>
                <td><a href="../#organization"><code>Organization</code></a></td>
                <td>Organizer details</td>
            </tr>
            <tr>
                <td><code>transaction</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/transaction/Transaction.java" target="_blank" rel="noopener"><code>Transaction</code></a></td>
                <td>The payment transaction of the reservation. <strong>Not defined</strong> if the reservation has no valid transaction</td>
            </tr>
        </tbody>
    </table>
</div>

### Reservation cancelled
`RESERVATION_CANCELLED`

Fired **synchronously** once one or more reservations have been cancelled.
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>reservationIds</code></td>
                <td><code>Collection&lt;String&gt;</code></td>
                <td>Cancelled reservation IDs</td>
            </tr>
            <tr>
                <td><code>reservations</code></td>
                <td><code>List&lt;</code><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/TicketReservation.java" target="_blank" rel="noopener"><code>TicketReservation</code></a><code>&gt;</code></td>
                <td>Cancelled reservations</td>
            </tr>
        </tbody>
    </table>
</div>

### Reservation expired
`RESERVATION_EXPIRED`

Fired **synchronously** once one or more reservations have expired.
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>reservationIds</code></td>
                <td><code>Collection&lt;String&gt;</code></td>
                <td>Cancelled reservation IDs</td>
            </tr>
            <tr>
                <td><code>reservations</code></td>
                <td><code>List&lt;</code><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/TicketReservation.java" target="_blank" rel="noopener"><code>TicketReservation</code></a><code>&gt;</code></td>
                <td>Cancelled reservations</td>
            </tr>
        </tbody>
    </table>
</div>

### Reservation validation
`RESERVATION_VALIDATION`

Fired **synchronously** when a reservation needs to be validated. No result expected, use the input [`BindingResult`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/validation/BindingResult.html) to add any validation errors
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>reservationId</code></td>
                <td><code>String</code></td>
                <td>Reservation ID</td>
            </tr>
            <tr>
                <td><code>reservation</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/TicketReservation.java" target="_blank" rel="noopener"><code>TicketReservation</code></a></td>
                <td>Reservation to validate</td>
            </tr>
            <tr>
                <td><code>form</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/controller/form/ContactAndTicketsForm.java" target="_blank" rel="noopener"><code>ContactAndTicketsForm</code></a> or <a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/controller/form/PaymentForm.java" target="_blank" rel="noopener"><code>PaymentForm</code></a></td>
                <td>Customer provided input values</td>
            </tr>
            <tr>
                <td><code>reservation</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/TicketReservation.java" target="_blank" rel="noopener"><code>TicketReservation</code></a></td>
                <td>Reservation to validate</td>
            </tr>
            <tr>
                <td><code>bindingResult</code></td>
                <td><a href="https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/validation/BindingResult.html" target="_blank" rel="noopener"><code>BindingResult</code></a></td>
                <td>Binding result to register any validation errors</td>
            </tr>
        </tbody>
    </table>
</div>

### Reservation seats lock
`RESERVATION_SEATS_LOCK`

Fired **synchronously** when a reservation request carries seats, after alf.io has assigned the tickets and before it returns the reservation ID. The script asks the external seating provider to hold the seats until alf.io releases them. A request without seats does not fire this event.

Expected result is [`SeatsLockResult`](https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/extension/SeatsLockResult.java). To accept the seats, return `{ locked: true }`. To refuse them, return `{ locked: false, unavailableSeats: [...] }` with the IDs of the seats that are already taken. In that case, alf.io refuses the reservation with the error `STEP_1_SEATS_NOT_AVAILABLE`. If the script throws an error or returns `null`, or if no script handles the event, alf.io refuses the reservation as well.

When alf.io accepts the seats, it stores each seat ID in the metadata of its ticket. Use `RESERVATION_EXPIRED`, `RESERVATION_CANCELLED`, `RESERVATION_CREDIT_NOTE_ISSUED` and `TICKET_CANCELLED` to release the seats, and `RESERVATION_CONFIRMED` to mark them as sold.

alf.io keeps exclusive control over the reservation, so the provider must not release the seats on its own. Release them only on the events above. The organizer can extend or shorten a reservation after the seats are locked, so `expiration` is not the end of the reservation. It is the later of the reservation expiration and the event start, for a provider that needs an expiration for its hold.

In two cases the provider can keep a seat that no reservation uses:

- A script fails while it releases seats. alf.io logs the error and does not run the script again.
- alf.io cannot save the reservation after the script has locked its seats. The reservation is then rolled back, and no release event follows.

To recover these seats, store `reservationId` with every hold. Make the release call of the provider safe to repeat, and retry it in the script when it fails. From time to time, compare the held seats with the tickets in alf.io, and release each seat that no ticket of its reservation has.
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>reservationId</code></td>
                <td><code>String</code></td>
                <td>Reservation ID</td>
            </tr>
            <tr>
                <td><code>expiration</code></td>
                <td><code>String</code></td>
                <td>The later of the reservation expiration and the event start, as an ISO-8601 instant (e.g. <code>2026-01-31T10:15:30Z</code>)</td>
            </tr>
            <tr>
                <td><code>seats</code></td>
                <td><code>List&lt;Map&lt;String, Object&gt;&gt;</code></td>
                <td>The requested seats, one for each ticket. Each item has <code>ticketId</code> (<code>int</code>), <code>ticketCategoryId</code> (<code>int</code>) and <code>seatId</code> (<code>String</code>), the seat ID as defined by the seating provider</td>
            </tr>
        </tbody>
    </table>
</div>

To make seat selection mandatory for an event, set the event configuration key `SEAT_SELECTION_REQUIRED` to `true`. With this setting, alf.io refuses a reservation request without seats with the error `STEP_1_SEATS_REQUIRED`.

The reservation API for administrators (`POST /api/v1/admin/event/{slug}/reservation`) follows the same rules: each item of `tickets` accepts a `seats` list, one seat ID for each ticket.

#### Seat picker

In the admin, both settings are in the **Seat selection** card of the event settings. When seat selection is required and `SEAT_PICKER_URL` is set, the event page shows the seat picker of the provider in a frame, above the ticket categories. The address must use https; http is accepted only for `localhost`, to test a picker during development.

The picker sends the chosen seats to the event page with `window.parent.postMessage(message, '*')`. Every message replaces the previous selection:

```javascript
{
    type: 'alfio.seat-selection',
    seats: [
        { ticketCategoryId: 12, seatId: 'A-1' },
        { ticketCategoryId: 12, seatId: 'A-2' }
    ]
}
```

The event page ignores a message that does not come from the frame, or from the origin of `SEAT_PICKER_URL`. It also ignores a message that refers to a category that is not on sale, contains the same seat twice, or has more seats than a buyer can take in a category. The number of tickets of each category is the number of its seats. The page sends the seats with the reservation request, which fires `RESERVATION_SEATS_LOCK`.

### Tax ID validation
`TAX_ID_NUMBER_VALIDATION`

Fired **synchronously** when a Tax ID (VAT/GST) number has to be validated. Please note that Alf.io already supports EU VAT validation (by calling the EU VIES web service). In these cases, the TAX_ID validation will be called only as fallback. Your extension should return a failed validation result if the country is not supported. You can find an example [here](https://github.com/alfio-event/alf.io-extensions/tree/master/tax-id/IT/v1)

Expected return type is `boolean`
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>taxIdNumber</code></td>
                <td><code>String</code></td>
                <td>TAX ID number to validate</td>
            </tr>
            <tr>
                <td><code>countryCode</code></td>
                <td><code>String</code></td>
                <td>ISO 3166 2-letters country code</td>
            </tr>
        </tbody>
    </table>
</div>

### Invoice generation
`INVOICE_GENERATION`

Fired **synchronously** when generating an invoice. This allows for an integration with external billing systems.

Expected result is [`InvoiceGeneration`](https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/extension/InvoiceGeneration.java) or `null`
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>reservationId</code></td>
                <td><code>String</code></td>
                <td>Reservation ID</td>
            </tr>
            <tr>
                <td><code>email</code></td>
                <td><code>String</code></td>
                <td>Customer email</td>
            </tr>
            <tr>
                <td><code>customerName</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/CustomerName.java" target="_blank" rel="noopener"><code>CustomerName</code></a></td>
                <td>Customer first/last name</td>
            </tr>
            <tr>
                <td><code>userLanguage</code></td>
                <td><code>String</code></td>
                <td>ISO 639-1 2-letters language code</td>
            </tr>
            <tr>
                <td><code>billingAddress</code></td>
                <td><code>String</code></td>
                <td>multi-line billing address</td>
            </tr>
            <tr>
                <td><code>billingDetails</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/BillingDetails.java" target="_blank" rel="noopener"><code>BillingDetails</code></a></td>
                <td>Billing data</td>
            </tr>
            <tr>
                <td><code>customerReference</code></td>
                <td><code>String</code></td>
                <td>Customer reference (PO number)</td>
            </tr>
            <tr>
                <td><code>reservationCost</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/TotalPrice.java" target="_blank" rel="noopener"><code>TotalPrice</code></a></td>
                <td>Reservation price details</td>
            </tr>
            <tr>
                <td><code>invoiceRequested</code></td>
                <td><code>boolean</code></td>
                <td>Wether customer has requested an invoice</td>
            </tr>
            <tr>
                <td><code>vatCountryCode</code></td>
                <td><code>String</code></td>
                <td>2-digit TAX ID Country code</td>
            </tr>
            <tr>
                <td><code>vatNr</code></td>
                <td><code>String</code></td>
                <td>TAX ID</td>
            </tr>
            <tr>
                <td><code>vatStatus</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/PriceContainer.java#L36" target="_blank" rel="noopener"><code>PriceContainer.VatStatus</code></a></td>
                <td>Tax application details</td>
            </tr>
            <tr>
                <td><code>organization</code></td>
                <td><a href="../#organization"><code>Organization</code></a></td>
                <td>Organizer details</td>
            </tr>
        </tbody>
    </table>
</div>

### Credit Note generation
`CREDIT_NOTE_GENERATION`

Fired **synchronously** when generating a credit note. This allows for an integration with external billing systems.

Expected result is [`CreditNoteGeneration`](https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/extension/CreditNoteGeneration.java) or `null`
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>reservationId</code></td>
                <td><code>String</code></td>
                <td>Reservation ID</td>
            </tr>
            <tr>
                <td><code>invoiceNumber</code></td>
                <td><code>String</code></td>
                <td>Invoice Number</td>
            </tr>
            <tr>
                <td><code>organization</code></td>
                <td><a href="../#organization"><code>Organization</code></a></td>
                <td>Organizer details</td>
            </tr>
        </tbody>
    </table>
</div>

### Credit Note generated
`CREDIT_NOTE_GENERATED`

Fired **asynchronously** after generating a credit note. This allows for an integration with external billing systems.
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>reservationId</code></td>
                <td><code>String</code></td>
                <td>Reservation ID</td>
            </tr>
            <tr>
                <td><code>reservation</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/TicketReservation.java" target="_blank" rel="noopener"><code>TicketReservation</code></a></td>
                <td>Reservation details</td>
            </tr>
            <tr>
                <td><code>billingDetails</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/BillingDetails.java" target="_blank" rel="noopener"><code>BillingDetails</code></a></td>
                <td>Billing data</td>
            </tr>
            <tr>
                <td><code>reservationCost</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/TotalPrice.java" target="_blank" rel="noopener"><code>TotalPrice</code></a></td>
                <td>Reservation price details</td>
            </tr>
            <tr>
                <td><code>billingDocumentId</code></td>
                <td><code>long</code></td>
                <td>Internal Billing Document ID</td>
            </tr>
        </tbody>
    </table>
</div>

### Stuck reservations
`STUCK_RESERVATIONS`

Fired **asynchronously** when one or more "stuck" reservations are detected. A reservation is considered to be "stuck" if it's expired while waiting for a confirmation from the payment provider
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>stuckReservationsId</code></td>
                <td><code>List&lt;String&gt;</code></td>
                <td>Stuck reservations IDs</td>
            </tr>
        </tbody>
    </table>
</div>

### Offline payments about to expire
`OFFLINE_RESERVATIONS_WILL_EXPIRE`

Fired **asynchronously** when one or more offline payments are going to expire.
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>reservations</code></td>
                <td><code>List&lt;</code><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/TicketReservationInfo.java" target="_blank" rel="noopener"><code>TicketReservationInfo</code></a><code>&gt;</code></td>
                <td>Reservation details</td>
            </tr>
        </tbody>
    </table>
</div>

### Refund issued
`REFUND_ISSUED`

Fired **asynchronously** after a refund has been issued.
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>reservation</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/TicketReservation.java" target="_blank" rel="noopener"><code>TicketReservation</code></a></td>
                <td>Reservation details</td>
            </tr>
            <tr>
                <td><code>transaction</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/Transaction.java" target="_blank" rel="noopener"><code>Transaction</code></a></td>
                <td>Transaction details</td>
            </tr>
            <tr>
                <td><code>paymentInfo</code></td>
                <td><a href="https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/PaymentInformation.java" target="_blank" rel="noopener"><code>PaymentInformation</code></a></td>
                <td>Payment information</td>
            </tr>
        </tbody>
    </table>
</div>

### Dynamic discount application
`DYNAMIC_DISCOUNT_APPLICATION`

Fired **synchronously** when customer selects ticket categories in the event page. This allows you to define different discount policies based on the actual selection. 

Expected result type: [`PromoCodeDiscount`](https://github.com/alfio-event/alf.io/blob/main/src/main/java/alfio/model/PromoCodeDiscount.java) or `null`
<div class="table-responsive table-hover">
    <table class="table table-sm td-initial">
        <thead>
            <tr>
                <th>Variable</th>
                <th>Type</th>
                <th>About</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td><code>quantityByCategory</code></td>
                <td><code>Map&lt;Integer, Long&gt;</code></td>
                <td>How many tickets are being purchased for each category</td>
            </tr>
            <tr>
                <td><code>reservationId</code></td>
                <td><code>String</code></td>
                <td>Reservation ID - <strong>may be undefined</strong></td>
            </tr>
        </tbody>
    </table>
</div>
