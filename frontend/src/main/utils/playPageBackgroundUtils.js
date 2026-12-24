import BackgroundDefault from "../../assets/PlayPageBackground.jpg";
import BackgroundSmiling from "../../assets/PlayPageBackground-Smiling.jpg";
import BackgroundNeutral from "../../assets/PlayPageBackground-Neutral.jpg";
import BackgroundFrowning from "../../assets/PlayPageBackground-Frowning.jpg";
import BackgroundDead from "../../assets/PlayPageBackground-Dead.jpg";
import { getCowFace } from "main/utils/cowFaces";

// The grass color along the bottom edge of every PlayPage background picture.
// PlayPage fills the rest of the page with it below the picture.
export const PLAY_PAGE_GRASS_GREEN = "#6aae76";

const BACKGROUNDS = {
  smiling: BackgroundSmiling,
  neutral: BackgroundNeutral,
  frowning: BackgroundFrowning,
  dead: BackgroundDead,
};

// Picks the PlayPage background from the farmer's average cow health (the
// same `farmer.cowHealth` value shown in FarmStats). The cow in it has the
// face that getCowFace picks: 75-100 smiling, 50-75 neutral, 25-50 frowning,
// 0-25 dead (x's over eyes), with the lower bound of each range inclusive.
// If health is not known (e.g. the farmer is still loading), the original
// background is used.
export const getPlayPageBackground = (cowHealth) => {
  const face = getCowFace(cowHealth);
  return face ? BACKGROUNDS[face.name] : BackgroundDefault;
};
