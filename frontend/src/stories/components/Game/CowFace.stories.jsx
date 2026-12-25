import CowFace from "main/components/Game/CowFace";

export default {
  title: "components/Game/CowFace",
  component: CowFace,
  args: { size: 48 },
};

export const Smiling = { args: { health: 90 } };
export const Neutral = { args: { health: 60 } };
export const Frowning = { args: { health: 30 } };
export const Dead = { args: { health: 10 } };
export const Large = { args: { health: 90, size: 118 } };
