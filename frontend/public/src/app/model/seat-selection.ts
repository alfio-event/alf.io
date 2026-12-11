export interface SeatSelectionConfiguration {
  enabled: boolean;
  pickerUrl: string | null;
}

export interface SelectedSeat {
  ticketCategoryId: number;
  seatId: string;
}

// the "type" of the messages that the seat picker posts to the event page
export const SEAT_SELECTION_MESSAGE_TYPE = 'alfio.seat-selection';

// the browsers consider these hosts secure without https
const LOCAL_HOSTS = ['localhost', '127.0.0.1', '[::1]'];

/**
 * The address of the seat picker, if it is https (or http on the local machine, for development)
 */
export function parsePickerUrl(pickerUrl: string | null | undefined): URL | null {
  if (pickerUrl == null || pickerUrl.trim() === '') {
    return null;
  }
  let url: URL;
  try {
    url = new URL(pickerUrl.trim());
  } catch {
    return null;
  }
  if (url.protocol === 'https:') {
    return url;
  }
  if (url.protocol === 'http:' && LOCAL_HOSTS.includes(url.hostname)) {
    return url;
  }
  return null;
}

/**
 * Reads the seats chosen in the picker from the data of a message:
 * {type: 'alfio.seat-selection', seats: [{ticketCategoryId: 1, seatId: 'A-1'}, ...]}
 *
 * Returns null if the message has a different shape, refers to a category that is not on sale,
 * chooses more seats than the category allows, or contains the same seat twice.
 *
 * @param data the data of the message
 * @param maxSeatsByCategory how many tickets can be bought in each category on sale, by category id
 */
export function parseSeatSelection(data: unknown, maxSeatsByCategory: Map<number, number>): SelectedSeat[] | null {
  if (data == null || typeof data !== 'object') {
    return null;
  }
  const message = data as {type?: unknown, seats?: unknown};
  if (message.type !== SEAT_SELECTION_MESSAGE_TYPE || !Array.isArray(message.seats)) {
    return null;
  }
  const result: SelectedSeat[] = [];
  const seatIds = new Set<string>();
  const countByCategory = new Map<number, number>();
  for (const item of message.seats) {
    if (item == null || typeof item !== 'object') {
      return null;
    }
    const {ticketCategoryId, seatId} = item as {ticketCategoryId?: unknown, seatId?: unknown};
    if (typeof ticketCategoryId !== 'number' || !maxSeatsByCategory.has(ticketCategoryId)) {
      return null;
    }
    if (typeof seatId !== 'string' || seatId.trim() === '' || seatId.length > 255 || seatIds.has(seatId)) {
      return null;
    }
    const count = (countByCategory.get(ticketCategoryId) ?? 0) + 1;
    if (count > maxSeatsByCategory.get(ticketCategoryId)) {
      return null;
    }
    countByCategory.set(ticketCategoryId, count);
    seatIds.add(seatId);
    result.push({ticketCategoryId, seatId});
  }
  return result;
}
