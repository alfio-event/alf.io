---
title: "Seat selection"
linkTitle: "Seat selection"
date: 2026-12-24
weight: 6
description: >
  How to let buyers choose their seats on a map
---

Buyers can choose their seats on a map on the event page. A seating provider draws the map and stores the seating plan of the venue. Prices, reservations, and payments stay in alf.io.

A provider supplies two parts:

- a **seat picker**, a web page with the seat map, which alf.io shows in a frame on the event page; some providers host this page, and others give you a file to host
- an **extension**, a script that holds the chosen seats and releases them when a reservation or a ticket is cancelled

The steps below apply to every provider. If you use Seatmap Pro, read [Set up Seatmap Pro](#set-up-seatmap-pro) first: it tells you what to prepare and which values to enter in these steps.

## Before you start

You need:

- an account with a seating provider, or a seat picker and an extension of your own
- the seating plan of the venue, prepared at the provider
- the address of the seat picker for your event; the address must use https
- access to **Extensions** and to the **Configuration** page of the event in alf.io

In alf.io, create one ticket category for each price zone of the seating plan, and set the ticket price there. The buyer always pays the price of the ticket category, even if the provider has its own prices.

## Install the extension of the provider

1. Open **Extensions** and select **Add new**.
2. In **Scope**, choose the organization that sells the tickets.
3. In **Name**, enter the name that the provider specifies.
4. Replace the sample in **Script** with the script of the provider, then select **Save**.
5. If the script has settings, open **Configuration**, choose the organization in **Show the configuration of**, go to **Extensions**, and fill them in.

Install the extension before you turn on seat selection. Without an extension that holds the seats, alf.io refuses every reservation with seats.

## Turn on seat selection for an event

1. Open the **Configuration** page of the event and find the **Seat selection** card.
2. Set **Buyers choose a seat for each ticket** to **Yes**.
3. In **Address of the seat map**, enter the address of the seat picker.
4. Select **Save**.

The event page now shows the map, and buyers no longer enter the number of tickets. alf.io counts the seats that the buyer chooses in each category.

## Test the event

Test the event before you announce it:

1. Open the event page, choose two seats, and complete a reservation.
2. Open the event page again and check that the map shows both seats as taken.
3. Cancel one of the two tickets and check that only its seat is free again.
4. Cancel the reservation and check that the other seat is free again.

If a step fails, open **Extensions** > **Show logs**.

## When alf.io holds and releases the seats

| In alf.io | What the extension must do |
|---|---|
| The buyer continues with the chosen seats | Hold all of the seats, or refuse the request if one of them is taken |
| The organizer cancels a ticket | Release the seat of that ticket |
| The reservation expires or is cancelled | Release the seats of the reservation |
| A credit note is issued for the reservation | Release the seats of the reservation |

If the extension refuses the seats, alf.io does not create the reservation, and the buyer chooses other seats.

If the extension fails to release a seat, alf.io writes the error to the extension log and does not try again. The seat stays taken at the provider until you release it there.

## Set up Seatmap Pro

[Seatmap Pro](https://seatmap.pro) is a commercial seating provider. You draw the venue in its editor, and it keeps the state of each seat. Its extension and seat picker for alf.io are open source, in the repository [seatmap-pro-alfio](https://github.com/sentry-i-am/seatmap-pro-alfio). The company Seatmap Pro maintains them.

Prepare the event in Seatmap Pro:

1. In the editor, draw the venue, create an event, and give each seat a price. These prices divide the seats into price zones. The buyer pays the price that you set in alf.io.
2. Copy the **Secret API key** and the **Public API key** of your organization from the **Admin** panel.
3. Upload the seat picker, one HTML file, to a web server that uses https.

Then follow the steps on this page with these values:

| Where in alf.io | What to enter |
|---|---|
| **Name** of the extension | `seatmapPro` |
| **Script** of the extension | The content of `extension/seatmap-pro.js` |
| **Seatmap Pro** card on the **Configuration** page of the organization | The secret API key as the organization token, and the public API key |
| **Seatmap Pro** card on the **Configuration** page of the event | The ID of the Seatmap Pro event, and the category pairs |
| **Address of the seat map** in the **Seat selection** card of the event | The address of the uploaded file, with the event ID, the public API key, and the category pairs |

A category pair connects a Seatmap Pro price to an alf.io ticket category. For example, in `101:12,102:13` the first pair is the price ID 101 and the category ID 12. Seats with that price are sold as tickets of that category. alf.io shows the category IDs in **Overview** > **Categories** of the event. The README of the extension explains how to get the price IDs.

With these pairs, the address of the seat map looks like this:

```text
https://example.com/picker/index.html?event=EVENT_ID&key=PUBLIC_KEY&categories=101:12,102:13
```

Never put the secret API key in this address, because every buyer can see it.

The extension sends Seatmap Pro the seat IDs and the reservation ID. It does not send the name or the email address of the buyer.

The [README of the extension](https://github.com/sentry-i-am/seatmap-pro-alfio#readme) has the full instructions, the error messages, and the limitations.

## Connect another provider

To connect another provider, or your own seat picker, see [Reservation seats lock](../../reference/extensions/reference/reservation/#reservation-seats-lock). That section describes the extension event and the message that the seat picker sends to the event page.
