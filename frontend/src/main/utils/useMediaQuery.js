import { useCallback, useSyncExternalStore } from "react";

// Returns true while the window matches a CSS media query, such as
// "(min-width: 992px)". The component is drawn again when that changes, for
// example when the window is resized or a phone is turned sideways.
export default function useMediaQuery(query) {
  const subscribe = useCallback(
    (onChange) => {
      const mediaQueryList = window.matchMedia(query);
      mediaQueryList.addEventListener("change", onChange);
      return () => mediaQueryList.removeEventListener("change", onChange);
    },
    [query],
  );

  return useSyncExternalStore(
    subscribe,
    () => window.matchMedia(query).matches,
  );
}
