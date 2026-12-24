import axios from "axios";
import { useMutation, useQueryClient } from "react-query";
import { useBackend } from "main/utils/useBackend";

const FILES_URL = "/api/admin/research-data/files";
const LEFT_OUT_URL = "/api/admin/research-data/left-out";
// A file of research data, or the list of names and participant numbers in it,
// which is only for admins (see issue #515)
const MAKE_URLS = {
  file: "/api/admin/research-data/file",
  names: "/api/admin/research-data/names",
};

const COULD_NOT_MAKE_FILE =
  "The file could not be made. Please try again in a moment.";

const filesKey = (gameId) => [FILES_URL, gameId];

// The files of research data that were made for a game, newest first.
export function useResearchDataFiles(gameId) {
  return useBackend(
    filesKey(gameId),
    // Stryker disable next-line StringLiteral : GET is the default, so "" is an equivalent mutant
    { method: "GET", url: FILES_URL, params: { gameId } },
    [],
  );
}

// How many players are left out of the file, because they agreed only to a test
// briefing and the game has an approved one (see issue #514).
export function usePlayersLeftOut(gameId) {
  return useBackend(
    [LEFT_OUT_URL, gameId],
    // Stryker disable next-line StringLiteral : GET is the default, so "" is an equivalent mutant
    { method: "GET", url: LEFT_OUT_URL, params: { gameId } },
    0,
  );
}

// The backend says what the file is called, such as
// "attachment; filename=happycows-research-data-game-3-2026-12-21.zip".
export function fileNameFrom(contentDisposition) {
  return contentDisposition.split("filename=")[1];
}

export function saveFile(blob, fileName) {
  const link = document.createElement("a");
  link.href = URL.createObjectURL(blob);
  link.download = fileName;
  link.click();
}

// The answer to a request for a file is always a Blob, also when the backend
// refuses, so its message has to be read out of the Blob.
export async function messageFrom(error) {
  try {
    const { message } = JSON.parse(await error.response.data.text());
    return message ?? COULD_NOT_MAKE_FILE;
  } catch {
    return COULD_NOT_MAKE_FILE;
  }
}

// Makes a file of research data (kind "file"), or the list of names (kind
// "names"), and saves it on the admin's computer. If the backend refuses, the
// error has a message to show.
export function useMakeResearchDataFile(gameId) {
  const queryClient = useQueryClient();

  return useMutation(
    async ({ kind, madeFor, gradesFinal }) => {
      try {
        const response = await axios({
          method: "POST",
          url: MAKE_URLS[kind],
          params: { gameId, madeFor, gradesFinal },
          responseType: "blob",
        });
        return {
          blob: response.data,
          fileName: fileNameFrom(response.headers["content-disposition"]),
        };
      } catch (error) {
        throw new Error(await messageFrom(error));
      }
    },
    {
      onSuccess: ({ blob, fileName }) => {
        saveFile(blob, fileName);
        queryClient.invalidateQueries(filesKey(gameId));
      },
    },
  );
}
