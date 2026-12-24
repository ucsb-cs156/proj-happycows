import { useBackend, useBackendMutation } from "main/utils/useBackend";

const OWNERS_URL = "/api/admin/owners";

// Who owns each course, game and consent briefing, and everyone who can own
// one. Only admins may ask. The data has the shape of
// fixtures/ownersFixtures.js, and is undefined until it has loaded.
// - options: for react-query, such as { enabled: false } for somebody who is not an admin
export function useOwners(options) {
  return useBackend(
    [OWNERS_URL],
    {
      // Stryker disable next-line StringLiteral: Axios treats an empty method as GET too.
      method: "GET",
      url: OWNERS_URL,
    },
    undefined,
    options,
  );
}

// For mutate({ id, ownerId }). An owner can be changed, but not removed.
// - kind: "course", "game" or "briefing"
export function useChangeOwner(kind) {
  return useBackendMutation(
    ({ id, ownerId }) => ({
      method: "PUT",
      url: `${OWNERS_URL}/${kind}`,
      params: { [`${kind}Id`]: id, ownerId },
    }),
    {},
    [OWNERS_URL],
  );
}
