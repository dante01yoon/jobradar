import type { Formats } from "next-intl";

/**
 * Named formats so a date looks the same everywhere it appears, and so a call
 * site reads `format.dateTime(value, "date")` rather than repeating an options
 * object. The time zone comes from the request config, not from here.
 */
export const formats = {
  dateTime: {
    /** Tables and detail rows: "2026. 8. 9. 오후 3:20" / "Aug 9, 2026, 3:20 PM". */
    dateTime: { dateStyle: "medium", timeStyle: "short" },
    /** Posting cards, where the time of day is noise. */
    date: { dateStyle: "medium" },
    /** Trend chart axis ticks — short enough not to collide. */
    monthDay: { month: "numeric", day: "numeric" },
  },
} satisfies Formats;
