import React from "react";
import { Alert } from "react-bootstrap";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import BannedWordForm from "main/components/BannedWords/BannedWordForm";
import BannedWordsTable from "main/components/BannedWords/BannedWordsTable";
import { useBackend, useBackendMutation } from "main/utils/useBackend";
import {
  BANNED_WORDS_QUERY_KEY,
  onPostSuccess,
  wordToAxiosParamsPost,
} from "main/utils/bannedWordUtils";

export default function AdminBannedWordsPage() {
  // Stryker disable all
  const { data: words } = useBackend(
    [BANNED_WORDS_QUERY_KEY],
    { method: "GET", url: BANNED_WORDS_QUERY_KEY },
    [],
  );
  // Stryker restore all

  const addMutation = useBackendMutation(
    wordToAxiosParamsPost,
    { onSuccess: onPostSuccess },
    [BANNED_WORDS_QUERY_KEY],
  );

  // The input is cleared only when the backend accepts the word, so a
  // rejected word (for example a duplicate) stays in the box to be edited.
  const submitAction = (data, clearInput) => {
    addMutation.mutate(data, { onSuccess: clearInput });
  };

  return (
    <BasicLayout>
      <div className="pt-2">
        <h2>Banned Words</h2>
        <p>
          Words and phrases on this list are censored with asterisks in game
          chat, and sending one puts the sender on a chat cooldown. Words are
          saved in lowercase.
        </p>
        <Alert variant="info" data-testid="AdminBannedWordsPage-shared">
          There is one list for every game. A word that you add or remove
          changes the chat in all games, including those of other instructors.
        </Alert>
        <BannedWordForm submitAction={submitAction} />
        <BannedWordsTable words={words} />
      </div>
    </BasicLayout>
  );
}
