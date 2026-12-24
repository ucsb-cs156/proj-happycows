import Smiling from "../../assets/cowFaces/CowFace-Smiling.jpg";
import Neutral from "../../assets/cowFaces/CowFace-Neutral.jpg";
import Frowning from "../../assets/cowFaces/CowFace-Frowning.jpg";
import Dead from "../../assets/cowFaces/CowFace-Dead.jpg";

// The four faces of the cow in the play page background (#355), from the
// healthiest down. A cow whose health is at least `from` has that face. The
// same face is shown in the background, next to Cow Health in Your Farm
// Stats, and for each herd in Your Herds (#457), so they always agree.
// Each picture is the head of the cow, cut out of that background.
export const COW_FACES = [
  { name: "smiling", from: 75, picture: Smiling, alt: "Smiling cow" },
  {
    name: "neutral",
    from: 50,
    picture: Neutral,
    alt: "Cow with a straight face",
  },
  { name: "frowning", from: 25, picture: Frowning, alt: "Frowning cow" },
  {
    name: "dead",
    from: -Infinity,
    picture: Dead,
    alt: "Cow with x's for eyes",
  },
];

// The face for a health from 0 to 100, or null if the health is not known
// (for example, while the farmer is still loading).
export const getCowFace = (cowHealth) => {
  if (cowHealth == null || Number.isNaN(Number(cowHealth))) {
    return null;
  }
  const health = Number(cowHealth);
  return COW_FACES.find((face) => health >= face.from);
};
