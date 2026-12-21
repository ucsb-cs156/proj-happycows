import { act, renderHook } from "@testing-library/react";
import useLocalStorage from "main/utils/useLocalStorage";

describe("useLocalStorage", () => {
  beforeEach(() => {
    localStorage.clear();
  });

  test("starts with the initial value, and stores it, when nothing is stored", () => {
    const { result } = renderHook(() => useLocalStorage("key", "id"));

    expect(result.current[0]).toBe("id");
    expect(localStorage.getItem("key")).toBe("id");
  });

  test("starts with the stored value", () => {
    localStorage.setItem("key", "email");

    const { result } = renderHook(() => useLocalStorage("key", "id"));

    expect(result.current[0]).toBe("email");
  });

  test("starts with a stored value that is allowed", () => {
    localStorage.setItem("key", "email");

    const { result } = renderHook(() =>
      useLocalStorage("key", "id", ["id", "email"]),
    );

    expect(result.current[0]).toBe("email");
    expect(localStorage.getItem("key")).toBe("email");
  });

  test("replaces a stored value that is not allowed with the initial value", () => {
    localStorage.setItem("key", "googleSub");

    const { result } = renderHook(() =>
      useLocalStorage("key", "id", ["id", "email"]),
    );

    expect(result.current[0]).toBe("id");
    expect(localStorage.getItem("key")).toBe("id");
  });

  test("stores each new value", () => {
    const { result } = renderHook(() => useLocalStorage("key", "id"));

    act(() => result.current[1]("email"));

    expect(result.current[0]).toBe("email");
    expect(localStorage.getItem("key")).toBe("email");
  });
});
