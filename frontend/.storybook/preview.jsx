import "../src/index.css";
import "bootstrap/dist/css/bootstrap.css";
import 'react-toastify/dist/ReactToastify.css';

import { setupWorker } from 'msw/browser'
import { mswLoader } from 'msw-storybook-addon/csf3'

import { useState } from "react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import { ToastContainer } from "react-toastify";

// Each story gets a QueryClient of its own, with an empty cache (issue #332).
// Storybook does not reload the page when you go to another story from the
// sidebar. With one QueryClient for the whole Storybook, a story first showed
// what earlier stories had fetched with the same query key: for instance, a
// story for a student showed the admin user of the story viewed before it.
function FreshQueryClient({ children }) {
    const [queryClient] = useState(() => new QueryClient());
    return <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>;
}

// Per https://storybook.js.org/docs/react/writing-stories/decorators#context-for-mocking
// Here, we provide the context needed for some of the components,
// e.g. the ones that rely on currentUser.
// The key makes a new FreshQueryClient whenever the story changes; changing a
// story's controls keeps its cache.

export const decorators = [
    (Story, context) => (
        <FreshQueryClient key={context.id}>
            <MemoryRouter>
                <ToastContainer />
                <Story />
            </MemoryRouter>
        </FreshQueryClient>
    )
];

/** @type { import('@storybook/react').Preview } */
const preview = {
    parameters: {
        controls: {
            matchers: {
                color: /(background|color)$/i,
                date: /Date$/i,
            },
        },
    },
    // The address of the service worker is relative, because on GitHub Pages the Storybook is in
    // a subfolder of the site. By default it is loaded from the root of the site, and then no
    // story works there.
    loaders: [
        mswLoader(async () => {
            const worker = setupWorker();
            await worker.start({
                onUnhandledRequest: "bypass",
                serviceWorker: { url: "./mockServiceWorker.js" },
            });
            return worker;
        }),
    ],
};

export default preview;