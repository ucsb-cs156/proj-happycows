import { useEffect, useState } from "react";

// Returns true while any part of the element that `ref` points to is on the
// screen, and false while the user has scrolled it out of view.
export default function useIsOnScreen(ref) {
  const [isOnScreen, setIsOnScreen] = useState(false);

  useEffect(() => {
    const observer = new IntersectionObserver((entries) => {
      // If it changed several times since the last call, the newest is last.
      setIsOnScreen(entries.at(-1).isIntersecting);
    });
    observer.observe(ref.current);
    return () => observer.disconnect();
  }, [ref]);

  return isOnScreen;
}
