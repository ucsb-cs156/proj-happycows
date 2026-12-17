import { renderHook } from "@testing-library/react";
import useMediaQuery from "main/utils/useMediaQuery";
import {
  setScreenWidth,
  watchedMediaQueries,
} from "tests/testutils/mockScreen";

describe("useMediaQuery tests", () => {
  test("says whether the window matches, and follows changes", () => {
    setScreenWidth(992);
    const { result } = renderHook(() => useMediaQuery("(min-width: 992px)"));
    expect(result.current).toBe(true);

    setScreenWidth(991);
    expect(result.current).toBe(false);

    setScreenWidth(1200);
    expect(result.current).toBe(true);
  });

  test("listens only to the current query, and stops when it is removed", () => {
    setScreenWidth(800);
    const { result, rerender, unmount } = renderHook(
      ({ query }) => useMediaQuery(query),
      { initialProps: { query: "(min-width: 992px)" } },
    );
    expect(result.current).toBe(false);
    expect(watchedMediaQueries()).toEqual(["(min-width: 992px)"]);

    rerender({ query: "(min-width: 768px)" });
    expect(result.current).toBe(true);
    expect(watchedMediaQueries()).toEqual(["(min-width: 768px)"]);

    unmount();
    expect(watchedMediaQueries()).toEqual([]);
  });
});
