import React, { useState } from "react";
import GenericDropdown from "main/components/Utils/GenericDropdown";

export default {
  title: "components/Utils/GenericDropdown",
  component: GenericDropdown,
};

const Template = (args) => {
  const [value, setValue] = useState(args.value);
  return <GenericDropdown {...args} value={value} setValue={setValue} />;
};

export const WithLabels = Template.bind({});
WithLabels.args = {
  value: "ASC",
  values: ["ASC", "DESC"],
  labels: { ASC: "Ascending", DESC: "Descending" },
  controlId: "Story.SortDirection",
  label: "Sort Direction",
};

export const WithoutLabels = Template.bind({});
WithoutLabels.args = {
  value: "20",
  values: ["20", "50", "100"],
  controlId: "Story.PageSize",
  label: "Page Size",
};
