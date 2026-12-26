import {
  padWithZero,
  timestampToDate,
  daysSinceTimestamp,
  formatTime,
  formatDateTime,
  formatPacificTimestamp,
  wallClockIn,
  formatPacificMoment,
  formatPacificDate,
  formatPacificShortDate,
} from "main/utils/dateUtils";

describe("dateUtils tests", () => {
  describe("padWithZero tests", () => {
    test("pads when less than 10", () => {
      expect(padWithZero(0)).toBe("00");
      expect(padWithZero(1)).toBe("01");
      expect(padWithZero(9)).toBe("09");
    });

    test("does not pad with 10 or greater", () => {
      expect(padWithZero(10)).toBe(10);
      expect(padWithZero(11)).toBe(11);
    });
  });

  describe("timestampToDate tests", () => {
    it("converts properly", () => {
      expect(timestampToDate(1653346250816)).toBe("2022-05-23");
    });
  });

  describe("daysSinceTimestamp tests", () => {
    it("calculates days properly", () => {
      vi.useFakeTimers().setSystemTime(new Date("2022-06-01"));
      expect(daysSinceTimestamp(1653346250816)).toBe(9);
    });
  });

  describe("formatDateTime tests", () => {
    it("should return empty string for null or empty input", () => {
      expect(formatDateTime(null)).toEqual("");
      expect(formatDateTime("")).toEqual("");
    });

    it("should return empty string for invalid date", () => {
      expect(formatDateTime("not-a-date")).toEqual("");
    });

    it("formats ISO date-time without seconds or timezone", () => {
      expect(formatDateTime("2024-12-12T00:00:00")).toMatch(
        /12\/12\/2024, 12:00 AM/,
      );
    });
  });

  describe("formatPacificTimestamp tests", () => {
    // These strings are naive Pacific LocalDateTimes with no timezone
    // offset (see FarmerActivityService/MilkTheCowsJob, issues #291/#318) -
    // formatPacificTimestamp must read their digits directly rather than
    // via `new Date(...)`, which would reinterpret them using the test
    // runner's own local timezone instead of Pacific.
    it("formats a morning (AM) timestamp", () => {
      expect(formatPacificTimestamp("2024-01-15T10:20:00")).toBe(
        "01/15/2024, 10:20 AM",
      );
    });

    it("formats an afternoon (PM) timestamp", () => {
      expect(formatPacificTimestamp("2024-01-15T14:05:00")).toBe(
        "01/15/2024, 2:05 PM",
      );
    });

    it("formats midnight as 12:00 AM", () => {
      expect(formatPacificTimestamp("2024-01-15T00:00:00")).toBe(
        "01/15/2024, 12:00 AM",
      );
    });

    it("formats noon as 12:00 PM", () => {
      expect(formatPacificTimestamp("2024-01-15T12:00:00")).toBe(
        "01/15/2024, 12:00 PM",
      );
    });

    it("returns an empty string for a null value", () => {
      expect(formatPacificTimestamp(null)).toBe("");
    });

    it("returns an empty string for a value that doesn't match the expected format", () => {
      expect(formatPacificTimestamp("not-a-date")).toBe("");
    });
  });

  // Chat messages and reports have moments, not Pacific wall-clock times
  // (see issue #325).
  describe("wallClockIn tests", () => {
    test("gives the wall-clock time of a moment in the time zone asked for", () => {
      const moment = "2023-08-07T01:12:54.767+00:00";
      expect(wallClockIn(moment, "UTC")).toBe("2023-08-07T01:12");
      expect(wallClockIn(moment, "Asia/Tokyo")).toBe("2023-08-07T10:12");
      expect(wallClockIn(moment, "America/Los_Angeles")).toBe(
        "2023-08-06T18:12",
      );
    });

    test("uses 24-hour time, with 00 at midnight", () => {
      expect(wallClockIn("2023-01-16T00:05:00Z", "UTC")).toBe(
        "2023-01-16T00:05",
      );
      expect(wallClockIn("2023-01-16T13:45:00Z", "UTC")).toBe(
        "2023-01-16T13:45",
      );
    });

    test("is null for something that is not a moment", () => {
      expect(wallClockIn(null, "UTC")).toBeNull();
      expect(wallClockIn(undefined, "UTC")).toBeNull();
      expect(wallClockIn("", "UTC")).toBeNull();
      expect(wallClockIn("not a date", "UTC")).toBeNull();
    });
  });

  describe("formatPacificMoment tests", () => {
    test("shows a moment in Pacific standard time in winter", () => {
      expect(formatPacificMoment("2023-01-15T20:00:00Z")).toBe(
        "01/15/2023, 12:00 PM",
      );
    });

    test("shows a moment in Pacific daylight time in summer, on the Pacific day", () => {
      expect(formatPacificMoment("2023-08-07T01:12:54.767+00:00")).toBe(
        "08/06/2023, 6:12 PM",
      );
    });

    test("reads moments with any number of decimals, or none, and any offset", () => {
      expect(formatPacificMoment("2023-08-07T01:12:54.767123Z")).toBe(
        "08/06/2023, 6:12 PM",
      );
      expect(formatPacificMoment("2023-08-07T01:12:54Z")).toBe(
        "08/06/2023, 6:12 PM",
      );
      expect(formatPacificMoment("2023-08-07T10:12:54+09:00")).toBe(
        "08/06/2023, 6:12 PM",
      );
    });

    test("shows midnight as 12 AM", () => {
      expect(formatPacificMoment("2023-01-16T08:05:00Z")).toBe(
        "01/16/2023, 12:05 AM",
      );
    });

    test("is empty for something that is not a moment", () => {
      expect(formatPacificMoment(null)).toBe("");
      expect(formatPacificMoment(undefined)).toBe("");
      expect(formatPacificMoment("not a date")).toBe("");
    });
  });

  describe("formatPacificShortDate tests", () => {
    test.each([
      ["2024-01-15T23:45:00", "Jan 15"],
      ["2024-02-01T00:00:00", "Feb 1"],
      ["2024-03-09T04:00:00", "Mar 9"],
      ["2024-04-30T04:00:00", "Apr 30"],
      ["2024-05-05T04:00:00", "May 5"],
      ["2024-06-16T20:55:00.01234", "Jun 16"],
      ["2024-07-04T04:00:00", "Jul 4"],
      ["2024-08-31T04:00:00", "Aug 31"],
      ["2024-09-10T04:00:00", "Sep 10"],
      ["2024-10-20T04:00:00", "Oct 20"],
      ["2024-11-11T04:00:00", "Nov 11"],
      ["2026-12-22T04:00:00", "Dec 22"],
    ])("%s is %s", (dateTime, expected) => {
      expect(formatPacificShortDate(dateTime)).toBe(expected);
    });

    test("returns an empty string for null", () => {
      expect(formatPacificShortDate(null)).toBe("");
    });

    test("returns an empty string for a string that is not a date", () => {
      expect(formatPacificShortDate("not-a-date")).toBe("");
    });
  });

  describe("formatPacificDate tests", () => {
    it("extracts the date portion from a naive Pacific timestamp", () => {
      expect(formatPacificDate("2024-01-15T23:45:00")).toBe("2024-01-15");
    });

    it("returns an empty string for a null value", () => {
      expect(formatPacificDate(null)).toBe("");
    });

    it("returns an empty string for a value that doesn't match the expected format", () => {
      expect(formatPacificDate("not-a-date")).toBe("");
    });
  });

  describe("formatTime tests", () => {
    it("should return empty string for null input", () => {
      expect(formatTime(null)).toEqual("");
    });

    it("should return `Online now` for less than 2 minutes", () => {
      const oneMinuteAgo = new Date(Date.now() - 60 * 1000).toISOString();
      expect(formatTime(oneMinuteAgo)).toEqual("Online now");
    });

    it("should return minutes ago format", () => {
      const thirtyMinutesAgo = new Date(
        Date.now() - 2 * 60 * 1000,
      ).toISOString();
      expect(formatTime(thirtyMinutesAgo)).toEqual("2 minutes ago");
    });

    it("should return hours ago format", () => {
      const threeHoursAgo = new Date(
        Date.now() - 3 * 60 * 60 * 1000,
      ).toISOString();
      expect(formatTime(threeHoursAgo)).toEqual("3 hours ago");
    });

    it("should return 1 hour ago for 1 hour", () => {
      const oneHourAgo = new Date(Date.now() - 60 * 60 * 1000).toISOString();
      expect(formatTime(oneHourAgo)).toEqual("1 hour ago");
    });

    it("should return days ago format", () => {
      const twoDaysAgo = new Date(
        Date.now() - 2 * 24 * 60 * 60 * 1000,
      ).toISOString();
      expect(formatTime(twoDaysAgo)).toEqual("2 days ago");
    });

    it("should return 1 day ago for 1 day", () => {
      const oneDayAgo = new Date(
        Date.now() - 24 * 60 * 60 * 1000,
      ).toISOString();
      expect(formatTime(oneDayAgo)).toEqual("1 day ago");
    });

    it("should return date string for over a week", () => {
      const twoWeeksAgo = new Date(Date.now() - 7 * 24 * 60 * 60 * 1000);
      expect(formatTime(twoWeeksAgo.toISOString())).toEqual(
        twoWeeksAgo.toLocaleDateString(),
      );
    });
  });
});
