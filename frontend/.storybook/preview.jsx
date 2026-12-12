import "../src/index.css";
import "bootstrap/dist/css/bootstrap.css";
import 'react-toastify/dist/ReactToastify.css';

import { setupWorker } from 'msw/browser'
import { mswLoader } from 'msw-storybook-addon/csf3'

import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import { ToastContainer } from "react-toastify";

const queryClient = new QueryClient();


// Per https://storybook.js.org/docs/react/writing-stories/decorators#context-for-mocking
// Here, we provide the context needed for some of the components,
// e.g. the ones that rely on currentUser

export const decorators = [
    (Story) => (
        <QueryClientProvider client={queryClient}>
            <MemoryRouter>
                <ToastContainer />
                <Story />
            </MemoryRouter>
        </QueryClientProvider>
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