// vitest.setup.js
import "@testing-library/jest-dom";
import { installMockScreen, resetMockScreen } from "tests/testutils/mockScreen";

installMockScreen();
afterEach(resetMockScreen);
