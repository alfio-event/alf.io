import { describe, expect, it } from 'vitest';
import {
    browserTimeZone,
    convertWallClock,
    IntervalZone,
    isCompleteDateTimeLocal,
    nowInZone,
    shiftWallClock,
} from './date-interval';

const HOST = {
    requestUpdate(): void {
    },
} as unknown as ConstructorParameters<typeof IntervalZone>[0];

describe('isCompleteDateTimeLocal', () => {
    it('accepts a complete value, also with seconds', () => {
        expect(isCompleteDateTimeLocal('2026-06-30T14:00')).toBe(true);
        expect(isCompleteDateTimeLocal('2026-06-30T14:00:30')).toBe(true);
    });

    it('rejects an empty or partial value', () => {
        expect(isCompleteDateTimeLocal('')).toBe(false);
        expect(isCompleteDateTimeLocal('2026-06-30')).toBe(false);
        expect(isCompleteDateTimeLocal('2026-06-30T14')).toBe(false);
    });
});

describe('convertWallClock', () => {
    it('converts between zones, keeping the instant', () => {
        // CET, winter: UTC+1
        expect(convertWallClock('2026-01-15T12:00', 'Europe/Zurich', 'UTC')).toBe('2026-01-15T11:00');
        // CEST, summer: UTC+2
        expect(convertWallClock('2026-06-15T12:00', 'Europe/Zurich', 'UTC')).toBe('2026-06-15T10:00');
        expect(convertWallClock('2026-06-15T10:00', 'UTC', 'Europe/Zurich')).toBe('2026-06-15T12:00');
    });

    it('crosses the day boundary when the offset requires it', () => {
        expect(convertWallClock('2026-01-01T00:30', 'Europe/Zurich', 'UTC')).toBe('2025-12-31T23:30');
    });

    it('round-trips', () => {
        const value = '2026-03-10T09:15';
        const there = convertWallClock(value, 'Europe/Zurich', 'America/New_York');
        expect(convertWallClock(there, 'America/New_York', 'Europe/Zurich')).toBe(value);
    });

    it('returns the value unchanged for the same zone, an incomplete value or an unknown zone', () => {
        expect(convertWallClock('2026-06-15T12:00', 'UTC', 'UTC')).toBe('2026-06-15T12:00');
        expect(convertWallClock('', 'Europe/Zurich', 'UTC')).toBe('');
        expect(convertWallClock('2026-06-15', 'Europe/Zurich', 'UTC')).toBe('2026-06-15');
        expect(convertWallClock('2026-06-15T12:00', 'Not/AZone', 'UTC')).toBe('2026-06-15T12:00');
    });

    it('drops the seconds some stored values carry', () => {
        expect(convertWallClock('2026-01-15T12:00:30', 'Europe/Zurich', 'UTC')).toBe('2026-01-15T11:00');
    });
});

describe('shiftWallClock', () => {
    it('moves by wall-clock time, across month and year boundaries', () => {
        const day = 24 * 60 * 60 * 1000;
        expect(shiftWallClock('2026-01-31T19:00', day)).toBe('2026-02-01T19:00');
        expect(shiftWallClock('2026-01-01T00:30', -60 * 60 * 1000)).toBe('2025-12-31T23:30');
    });

    it('keeps the wall-clock duration across a DST change', () => {
        // Europe/Zurich switches to DST on 2026-03-29: a wall-clock shift ignores it
        const week = 7 * 24 * 60 * 60 * 1000;
        expect(shiftWallClock('2026-03-25T19:00', week)).toBe('2026-04-01T19:00');
    });
});

describe('nowInZone', () => {
    it('returns a complete datetime-local value', () => {
        expect(isCompleteDateTimeLocal(nowInZone('Europe/Zurich'))).toBe(true);
        expect(isCompleteDateTimeLocal(nowInZone('UTC'))).toBe(true);
    });
});

describe('IntervalZone', () => {
    it('defaults to the reference zone: entry and stored values coincide', () => {
        const zone = new IntervalZone(HOST, () => 'Europe/Zurich');
        expect(zone.zone).toBe('Europe/Zurich');
        expect(zone.toEntry('2026-06-15T12:00')).toBe('2026-06-15T12:00');
        expect(zone.toReference('2026-06-15T12:00')).toBe('2026-06-15T12:00');
    });

    it('falls back to the browser zone without a reference', () => {
        const zone = new IntervalZone(HOST, () => '');
        expect(zone.referenceZone).toBe(browserTimeZone());
    });

    it('shows the selector only when the browser zone differs from the reference zone', () => {
        const away = new IntervalZone(HOST, () => 'Pacific/Apia');
        expect(away.selectorVisible).toBe(true);
        const home = new IntervalZone(HOST, () => browserTimeZone());
        expect(home.selectorVisible).toBe(false);
        // no reference yet: the browser zone is the reference, so there is nothing to choose
        const unset = new IntervalZone(HOST, () => '');
        expect(unset.selectorVisible).toBe(false);
        expect(unset.zone).toBe(browserTimeZone());
    });

    it('offers each zone once: reference first, then the browser zone and UTC', () => {
        const zone = new IntervalZone(HOST, () => 'Pacific/Apia');
        const options = zone.options();
        expect(options[0]).toEqual({choice: 'reference', zone: 'Pacific/Apia'});
        const zones = options.map((option) => option.zone);
        expect(new Set(zones).size).toBe(zones.length);
        expect(zones).toContain('UTC');
    });

    it('does not repeat UTC when it is the reference zone', () => {
        const zone = new IntervalZone(HOST, () => 'UTC');
        const options = zone.options();
        expect(options.filter((option) => option.zone === 'UTC')).toEqual([{choice: 'reference', zone: 'UTC'}]);
    });
});
