import { act, renderHook, waitFor } from "@testing-library/react";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { QueryClient, QueryClientProvider } from "react-query";
import { useChangeOwner } from "main/utils/owners";

// The tests of the Owner component cover the rest of utils/owners.
describe("utils/owners tests", () => {
  test("changing an owner loads the owners again, and nothing else", async () => {
    const axiosMock = new AxiosMockAdapter(axios);
    axiosMock.onPut("/api/admin/owners/game").reply(200, {});
    const queryClient = new QueryClient();
    const invalidateQueries = vi.spyOn(queryClient, "invalidateQueries");
    const { result } = renderHook(() => useChangeOwner("game"), {
      wrapper: ({ children }) => (
        <QueryClientProvider client={queryClient}>
          {children}
        </QueryClientProvider>
      ),
    });

    act(() => result.current.mutate({ id: 1, ownerId: 2 }));

    await waitFor(() => expect(invalidateQueries).toHaveBeenCalledTimes(1));
    expect(invalidateQueries).toHaveBeenCalledWith(["/api/admin/owners"]);
    axiosMock.restore();
  });
});
