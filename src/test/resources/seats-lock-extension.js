/**
 * Test extension for RESERVATION_SEATS_LOCK and TICKET_CANCELLED.
 * It stands in for an external seating provider:
 * - a seat id starting with "TAKEN" is reported as unavailable;
 * - the seat id "FAIL" makes the script throw;
 * - any other seat is held;
 * - on TICKET_CANCELLED, the released seat ids are written to the extension log.
 * The script only reads its input and does not modify Java objects.
 */
function getScriptMetadata() {
    return {
        id: 'seatsLockTest',
        displayName: 'Seats lock test',
        version: 0,
        async: false,
        events: [
            'RESERVATION_SEATS_LOCK',
            'TICKET_CANCELLED'
        ]
    };
}

function executeScript(scriptEvent) {
    if (String(scriptEvent) === 'TICKET_CANCELLED') {
        var released = [];
        for (var j = 0; j < seatIds.size(); j++) {
            released.push(String(seatIds.get(j)));
        }
        extensionLogger.logInfo('released seats: ' + released.join(','));
        return true;
    }
    if (!reservationId || !expiration || seats.size() == 0) {
        throw new Error('unexpected payload');
    }
    var unavailable = [];
    for (var i = 0; i < seats.size(); i++) {
        var seatId = String(seats.get(i).seatId);
        if (seatId === 'FAIL') {
            throw new Error('seating provider unreachable');
        }
        if (seatId.indexOf('TAKEN') === 0) {
            unavailable.push(seatId);
        }
    }
    if (unavailable.length > 0) {
        return {
            locked: false,
            unavailableSeats: unavailable
        };
    }
    return {
        locked: true
    };
}
