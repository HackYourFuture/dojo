const EMPLOYMENT_HISTORY_QUERY_KEY = 'employmentHistory';

export const githubContributionsKeys = {
  // The handle is in the key, so the graph reloads when the handle changes.
  detail: (traineeId: string, githubHandle: string | null | undefined) =>
    ['githubContributions', traineeId, githubHandle] as const,
};

export const employmentHistoryKeys = {
  list: (traineeId: string) => [EMPLOYMENT_HISTORY_QUERY_KEY, 'list', traineeId] as const,
};
