import React from "react";
import BannedWordsTable from "main/components/BannedWords/BannedWordsTable";
import { bannedWordsFixtures } from "fixtures/bannedWordsFixtures";
import { http, HttpResponse } from "msw";

export default {
  title: "components/BannedWords/BannedWordsTable",
  component: BannedWordsTable,
};

const Template = (args) => <BannedWordsTable {...args} />;

export const Empty = Template.bind({});
Empty.args = {
  words: [],
};

export const ThreeWords = Template.bind({});
ThreeWords.args = {
  words: bannedWordsFixtures.threeWords,
};
ThreeWords.parameters = {
  msw: [
    http.delete("/api/admin/bannedwords", () => {
      return HttpResponse.json(
        { message: "BannedWord with id 1 deleted" },
        { status: 200 },
      );
    }),
  ],
};
