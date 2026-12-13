/**
 * Second test extension for RESERVATION_SEATS_LOCK: it holds every seat it receives.
 * Combined with seats-lock-extension.js, it checks that a rejection from one script
 * is not hidden by another script that accepts the same seats.
 */
function getScriptMetadata() {
    return {
        id: 'seatsLockAcceptAllTest',
        displayName: 'Seats lock test (accept all)',
        version: 0,
        async: false,
        events: [
            'RESERVATION_SEATS_LOCK'
        ]
    };
}

function executeScript(scriptEvent) {
    return {
        locked: true
    };
}
