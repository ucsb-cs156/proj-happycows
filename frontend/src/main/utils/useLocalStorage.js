import { useState } from "react";

// A drop-in replacement for useState that remembers the value in
// localStorage under `key`, as in proj-courses. The value is read from
// localStorage the first time; if it is missing, or `allowedValues` is given
// and the stored value is not one of them, `initialValue` is used instead (and
// stored). Values are stored, and returned, as strings.
export default function useLocalStorage(key, initialValue, allowedValues) {
  const [storedValue, setStoredValue] = useState(() => {
    const item = localStorage.getItem(key);
    if (item === null || (allowedValues && !allowedValues.includes(item))) {
      localStorage.setItem(key, initialValue);
      return initialValue;
    }
    return item;
  });

  const setValue = (value) => {
    setStoredValue(value);
    localStorage.setItem(key, value);
  };

  return [storedValue, setValue];
}
