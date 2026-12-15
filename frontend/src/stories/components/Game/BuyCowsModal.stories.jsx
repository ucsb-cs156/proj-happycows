import React from "react";
import BuyCowsModal from "main/components/Game/BuyCowsModal";

export default {
  title: "components/Game/BuyCowsModal",
  component: BuyCowsModal,
};

const Template = (args) => {
  const [isOpen, setIsOpen] = React.useState(true);

  const onBuy = (farmer, num) => {
    console.log(`Buy ${num} cows for farmer:`, farmer);
    args.onBuy(farmer, num);
    setIsOpen(false);
  };

  return (
    <BuyCowsModal
      {...args}
      isOpen={isOpen}
      onClose={() => setIsOpen(false)}
      onBuy={onBuy}
    />
  );
};

export const BuyCows = Template.bind({});

BuyCows.args = {
  number: 1,
  farmer: { username: "testuser", gameId: 1 },
};
