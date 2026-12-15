import {
  BANNED_WORDS_QUERY_KEY,
  cellToAxiosParamsDelete,
  onDeleteSuccess,
  onPostSuccess,
  wordToAxiosParamsPost,
} from "main/utils/bannedWordUtils";
import { vi } from "vitest";

const mockToast = vi.fn();
vi.mock("react-toastify", async (importOriginal) => {
  const original = await importOriginal();
  return {
    ...original,
    toast: (message) => mockToast(message),
  };
});

describe("bannedWordUtils tests", () => {
  beforeEach(() => {
    mockToast.mockClear();
  });

  test("BANNED_WORDS_QUERY_KEY is the list endpoint", () => {
    expect(BANNED_WORDS_QUERY_KEY).toBe("/api/admin/bannedwords/all");
  });

  test("onDeleteSuccess shows the backend message in a toast", () => {
    onDeleteSuccess({ message: "BannedWord with id 1 deleted" });
    expect(mockToast).toHaveBeenCalledWith("BannedWord with id 1 deleted");
  });

  test("cellToAxiosParamsDelete returns correct axios params", () => {
    const cell = { row: { values: { id: 42 } } };
    expect(cellToAxiosParamsDelete(cell)).toEqual({
      url: "/api/admin/bannedwords",
      method: "DELETE",
      params: { id: 42 },
    });
  });

  test("wordToAxiosParamsPost returns correct axios params", () => {
    expect(wordToAxiosParamsPost({ word: "darn" })).toEqual({
      url: "/api/admin/bannedwords/post",
      method: "POST",
      params: { word: "darn" },
    });
  });

  test("onPostSuccess shows the saved word in a toast", () => {
    onPostSuccess({ id: 1, word: "darn" });
    expect(mockToast).toHaveBeenCalledWith(
      '"darn" was added to the banned word list',
    );
  });
});
