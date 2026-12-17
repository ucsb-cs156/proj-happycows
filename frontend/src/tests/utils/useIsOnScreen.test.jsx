import { renderHook } from "@testing-library/react";
import useIsOnScreen from "main/utils/useIsOnScreen";
import { setOnScreen, watchedElements } from "tests/testutils/mockScreen";

describe("useIsOnScreen tests", () => {
  const makeRef = () => ({ current: document.createElement("div") });

  test("is false until the element is on the screen, and follows changes", () => {
    const ref = makeRef();
    const { result } = renderHook(() => useIsOnScreen(ref));
    expect(result.current).toBe(false);

    setOnScreen(ref.current, true);
    expect(result.current).toBe(true);

    setOnScreen(ref.current, false);
    expect(result.current).toBe(false);
  });

  test("uses the newest change when there are several at once", () => {
    const ref = makeRef();
    const { result } = renderHook(() => useIsOnScreen(ref));

    setOnScreen(ref.current, false, true);
    expect(result.current).toBe(true);

    setOnScreen(ref.current, true, false);
    expect(result.current).toBe(false);
  });

  test("watches only the current element, and stops when it is removed", () => {
    const first = makeRef();
    const second = makeRef();
    const { rerender, unmount } = renderHook(({ ref }) => useIsOnScreen(ref), {
      initialProps: { ref: first },
    });
    expect(watchedElements()).toEqual([first.current]);

    rerender({ ref: second });
    expect(watchedElements()).toHaveLength(1);
    expect(watchedElements()[0]).toBe(second.current);

    unmount();
    expect(watchedElements()).toEqual([]);
  });
});
