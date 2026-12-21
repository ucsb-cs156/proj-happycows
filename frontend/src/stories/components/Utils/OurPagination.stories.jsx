import React, { useState } from "react";
import OurPagination from "main/components/Utils/OurPagination";

export default {
  title: "components/Utils/OurPagination",
  component: OurPagination,
};

const Template = (args) => {
  const [page, setPage] = useState(args.currentActivePage);
  return (
    <OurPagination
      {...args}
      currentActivePage={page}
      updateActivePage={setPage}
    />
  );
};

export const FivePages = Template.bind({});
FivePages.args = { currentActivePage: 1, totalPages: 5 };

export const TwentyPages = Template.bind({});
TwentyPages.args = { currentActivePage: 10, totalPages: 20 };

export const NoResults = Template.bind({});
NoResults.args = { currentActivePage: 1, totalPages: 0 };
