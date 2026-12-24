import React from "react";

import { getCowFace } from "main/utils/cowFaces";

/**
 * A small square picture of the head of the cow from the play page
 * background, with the face for this health (see cowFaces.js). Shows nothing
 * if the health is not known.
 *
 * - health: from 0 to 100
 * - size: the width and height, in pixels
 */
export default function CowFace({ health, size, testid = "CowFace" }) {
  const face = getCowFace(health);
  if (!face) {
    return null;
  }
  return (
    <img
      src={face.picture}
      alt={face.alt}
      width={size}
      height={size}
      // The width and height above keep their space while the picture
      // loads, and flex-shrink-0 keeps a narrow card from squeezing it.
      className="rounded border flex-shrink-0"
      data-testid={testid}
    />
  );
}
