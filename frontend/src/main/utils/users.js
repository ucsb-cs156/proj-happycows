import { useBackendMutation } from "./useBackend";

export function useSuspendUser() {
  return useBackendMutation(
    (cell) => ({
      method: "post",
      url: "/api/admin/users/suspend",
      params: { userId: cell.row.values.id },
    }),
    {},
    // Stryker disable next-line all : hard to set up test for query key invalidation for mutations
    "users",
  );
}

export function useRestoreUser() {
  return useBackendMutation(
    (cell) => ({
      method: "post",
      url: "/api/admin/users/restore",
      params: { userId: cell.row.values.id },
    }),
    {},
    // Stryker disable next-line all : hard to set up test for query key invalidation for mutations
    "users",
  );
}

export function useMakeInstructor() {
  return useBackendMutation(
    (cell) => ({
      method: "post",
      url: "/api/admin/users/makeInstructor",
      params: { userId: cell.row.values.id },
    }),
    {},
    // Stryker disable next-line all : hard to set up test for query key invalidation for mutations
    "users",
  );
}

export function useRemoveInstructor() {
  return useBackendMutation(
    (cell) => ({
      method: "post",
      url: "/api/admin/users/removeInstructor",
      params: { userId: cell.row.values.id },
    }),
    {},
    // Stryker disable next-line all : hard to set up test for query key invalidation for mutations
    "users",
  );
}
