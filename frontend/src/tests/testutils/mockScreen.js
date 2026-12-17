import { act } from "@testing-library/react";

// The tests run in jsdom, which does not lay pages out. It has no
// window.matchMedia and no IntersectionObserver, so this file has simple ones
// that tests can control. vitest.setup.js installs them for every test.

const DEFAULT_WIDTH = 1024; // the width that jsdom gives every window

const mediaListeners = new Map(); // from each listener to its query
const intersectionObservers = new Set();

// Understands only the kind of query that the app uses: "(min-width: 992px)".
// The charts library asks other things, such as "(pointer: fine)". The answer
// to those is no, which is what it assumes when there is no matchMedia.
const matchMedia = (query) => {
  const minWidth = query.match(/^\(min-width: (\d+)px\)$/)?.[1];
  return {
    matches: window.innerWidth >= Number(minWidth),
    addEventListener: (type, listener) => {
      if (type === "change") mediaListeners.set(listener, query);
    },
    removeEventListener: (type, listener) => {
      if (type === "change") mediaListeners.delete(listener);
    },
  };
};

class FakeIntersectionObserver {
  constructor(callback) {
    this.callback = callback;
  }
  observe(element) {
    this.element = element;
    intersectionObservers.add(this);
  }
  disconnect() {
    intersectionObservers.delete(this);
  }
}

export const installMockScreen = () => {
  window.matchMedia = matchMedia;
  window.IntersectionObserver = FakeIntersectionObserver;
};

export const resetMockScreen = () => {
  window.innerWidth = DEFAULT_WIDTH;
  mediaListeners.clear();
  intersectionObservers.clear();
};

// Changes the width of the window, like turning a phone
export const setScreenWidth = (width) => {
  act(() => {
    window.innerWidth = width;
    [...mediaListeners.keys()].forEach((listener) => listener());
  });
};

// Scrolls an element into view (true) or out of view (false). Several values
// mean that it changed several times before the browser reported it.
export const setOnScreen = (element, ...values) => {
  act(() => {
    intersectionObservers.forEach((observer) => {
      if (observer.element === element) {
        observer.callback(values.map((isIntersecting) => ({ isIntersecting })));
      }
    });
  });
};

// What the page is listening for now, to check that it stops when it should
export const watchedMediaQueries = () => [...mediaListeners.values()];
export const watchedElements = () =>
  [...intersectionObservers].map((observer) => observer.element);
