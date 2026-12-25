import React from "react";

import FarmStats from "main/components/Game/FarmStats";
import farmerFixtures from "fixtures/farmerFixtures";

export default {
  title: "components/Game/FarmStats",
  component: FarmStats,
};

const Template = (args) => {
  return <FarmStats {...args} />;
};

export const Uncontrolled = Template.bind({});

Uncontrolled.args = {
  farmer: farmerFixtures.oneFarmer[0],
};

// The cow next to Cow Health has a different face at each level (#457).
const farmerAt = (cowHealth) => ({ ...farmerFixtures.oneFarmer[0], cowHealth });

export const Neutral = Template.bind({});
Neutral.args = { farmer: farmerAt(63) };

export const Frowning = Template.bind({});
Frowning.args = { farmer: farmerAt(37.25) };

export const Dead = Template.bind({});
Dead.args = { farmer: farmerAt(12) };
