import { toast } from "react-toastify";

export const BANNED_WORDS_QUERY_KEY = "/api/admin/bannedwords/all";

export function onDeleteSuccess(response) {
  toast(response.message);
}

export function cellToAxiosParamsDelete(cell) {
  return {
    url: "/api/admin/bannedwords",
    method: "DELETE",
    params: {
      id: cell.row.values.id,
    },
  };
}

export function wordToAxiosParamsPost(data) {
  return {
    url: "/api/admin/bannedwords/post",
    method: "POST",
    params: {
      word: data.word,
    },
  };
}

export function onPostSuccess(saved) {
  toast(`"${saved.word}" was added to the banned word list`);
}
