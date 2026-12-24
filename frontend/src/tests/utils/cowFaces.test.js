import { COW_FACES, getCowFace } from "main/utils/cowFaces";
import { getPlayPageBackground } from "main/utils/playPageBackgroundUtils";

describe("getCowFace", () => {
  test.each([
    [100, "smiling", "CowFace-Smiling", "Smiling cow"],
    [75, "smiling", "CowFace-Smiling", "Smiling cow"],
    [74.99, "neutral", "CowFace-Neutral", "Cow with a straight face"],
    [50, "neutral", "CowFace-Neutral", "Cow with a straight face"],
    [49.99, "frowning", "CowFace-Frowning", "Frowning cow"],
    [25, "frowning", "CowFace-Frowning", "Frowning cow"],
    [24.99, "dead", "CowFace-Dead", "Cow with x's for eyes"],
    [0, "dead", "CowFace-Dead", "Cow with x's for eyes"],
    [-3, "dead", "CowFace-Dead", "Cow with x's for eyes"],
    ["62.5", "neutral", "CowFace-Neutral", "Cow with a straight face"],
  ])("health %p has the %s face", (health, name, picture, alt) => {
    const face = getCowFace(health);
    expect(face.name).toBe(name);
    expect(face.picture).toContain(picture);
    expect(face.alt).toBe(alt);
  });

  test.each([[undefined], [null], [NaN], ["abc"]])(
    "unknown health %p has no face",
    (health) => {
      expect(getCowFace(health)).toBeNull();
    },
  );

  test("lists the faces from the healthiest down", () => {
    expect(COW_FACES.map((face) => face.name)).toEqual([
      "smiling",
      "neutral",
      "frowning",
      "dead",
    ]);
  });

  test.each([100, 75, 74.99, 50, 49.99, 25, 24.99, 0, -3])(
    "at health %p, the background has the same face",
    (health) => {
      const face = getCowFace(health).name;
      const capitalized = face[0].toUpperCase() + face.slice(1);
      expect(getPlayPageBackground(health)).toContain(
        `PlayPageBackground-${capitalized}`,
      );
    },
  );
});
