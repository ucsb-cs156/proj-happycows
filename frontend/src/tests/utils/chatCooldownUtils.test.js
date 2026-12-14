import { describe, test, expect } from "vitest";
import {
  formatCooldownRemaining,
  cooldownErrorMessage,
  cooldownSecondsFromMessage,
  sendErrorMessage,
} from "main/utils/chatCooldownUtils";

describe("chatCooldownUtils", () => {
  test.each([
    [0, "0 seconds"],
    [1, "1 second"],
    [45, "45 seconds"],
    [59, "59 seconds"],
    [60, "1 minute"],
    [61, "1 minute 1 second"],
    [120, "2 minutes"],
    [125, "2 minutes 5 seconds"],
  ])("formatCooldownRemaining(%i) is %j", (input, expected) => {
    expect(formatCooldownRemaining(input)).toBe(expected);
  });

  test("cooldownErrorMessage includes the formatted remaining time", () => {
    expect(cooldownErrorMessage(90)).toBe(
      "You are on a chat cooldown. You can send messages again in 1 minute 30 seconds.",
    );
  });

  test.each([
    ["You are on a chat cooldown for 125 more seconds", 125],
    ["You are on a chat cooldown for 1 more seconds", 1],
    ["You are on a chat cooldown for 125 more seconds!", null],
    ["Oops, You are on a chat cooldown for 125 more seconds", null],
    ["You are on a chat cooldown for  more seconds", null],
    ["Forbidden", null],
    ["", null],
    [undefined, null],
    [null, null],
  ])("cooldownSecondsFromMessage(%j) is %j", (input, expected) => {
    expect(cooldownSecondsFromMessage(input)).toBe(expected);
  });

  describe("sendErrorMessage", () => {
    test("formats the time remaining for a cooldown rejection", () => {
      const error = {
        response: {
          data: { message: "You are on a chat cooldown for 125 more seconds" },
        },
      };
      expect(sendErrorMessage(error)).toBe(
        "You are on a chat cooldown. You can send messages again in 2 minutes 5 seconds.",
      );
    });

    test("uses the backend message for other errors", () => {
      const error = { response: { data: { message: "Forbidden" } } };
      expect(sendErrorMessage(error)).toBe("Forbidden");
    });

    test.each([
      ["no message", { response: { data: {} } }],
      ["empty message", { response: { data: { message: "" } } }],
      ["no data", { response: {} }],
      ["no response", {}],
      ["undefined error", undefined],
    ])("falls back to a generic message when there is %s", (_label, error) => {
      expect(sendErrorMessage(error)).toBe("Unable to send message.");
    });
  });
});
