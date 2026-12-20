import { useBackend, useBackendMutation } from "main/utils/useBackend";

const OWNERS_URL = "/api/admin/owners";

// Who owns each course and game, and everyone who can own one. Only admins
// may ask. The data has the shape of fixtures/ownersFixtures.js, and is
// undefined until it has loaded.
export function useOwners() {
  return useBackend([OWNERS_URL], {
    // Stryker disable next-line StringLiteral: Axios treats an empty method as GET too.
    method: "GET",
    url: OWNERS_URL,
  });
}

// For mutate({ id, ownerId }). An owner can be changed, but not removed.
// - kind: "course" or "game"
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
