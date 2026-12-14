// Ported from the f26-15 team's chat cooldown work:
// https://github.com/ucsb-cs156-f26/proj-happycows-f26-15/pull/48

const plural = (count, unit) => `${count} ${unit}${count === 1 ? "" : "s"}`;

export function formatCooldownRemaining(totalSeconds) {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  if (minutes === 0) {
    return plural(seconds, "second");
  }
  if (seconds === 0) {
    return plural(minutes, "minute");
  }
  return `${plural(minutes, "minute")} ${plural(seconds, "second")}`;
}

export function cooldownErrorMessage(totalSeconds) {
  return `You are on a chat cooldown. You can send messages again in ${formatCooldownRemaining(totalSeconds)}.`;
}

// The backend rejects a post from a user on cooldown with 403 and a message
// like "You are on a chat cooldown for 125 more seconds". Returns the number
// of seconds from such a message, or null for any other message (including
// undefined or null, which exec coerces to strings the anchored regex rejects).
const COOLDOWN_MESSAGE = /^You are on a chat cooldown for (\d+) more seconds$/;

export function cooldownSecondsFromMessage(message) {
  const match = COOLDOWN_MESSAGE.exec(message);
  return match ? Number(match[1]) : null;
}

// Error toast text for a failed chat post: the formatted cooldown time when
// the backend said the sender is on cooldown, else the backend's message,
// else a generic message.
export function sendErrorMessage(error) {
  const message = error?.response?.data?.message;
  const seconds = cooldownSecondsFromMessage(message);
  if (seconds !== null) {
    return cooldownErrorMessage(seconds);
  }
  return message || "Unable to send message.";
}
