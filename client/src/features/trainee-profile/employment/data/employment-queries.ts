import { EmploymentHistory } from '../models/employment-history';
import { employmentHistoryKeys, githubContributionsKeys } from './keys';
import { getEmploymentHistory, getGitHubContributions } from '../api/api';
import { useQuery } from '@tanstack/react-query';

// The GitHub contribution calendar of a trainee.
export const useGetGitHubContributions = (traineeId: string, githubHandle: string | null | undefined) => {
  return useQuery({
    queryKey: githubContributionsKeys.detail(traineeId, githubHandle),
    queryFn: () => getGitHubContributions(traineeId),
    enabled: !!traineeId && !!githubHandle,
    // The server already asked GitHub, so asking again gives the same answer.
    retry: false,
  });
};

/**
 * Hook to get employments of a trainee.
 * @param {string} traineeId the id of the trainee to get the employments from.
 * @returns {UseQueryResult<EmploymentHistory[], Error>} the employments of the trainee.
 */
export const useGetEmploymentHistory = (traineeId: string) => {
  return useQuery({
    queryKey: employmentHistoryKeys.list(traineeId),
    queryFn: async () => {
      const data = await getEmploymentHistory(traineeId);
      return orderEmploymentHistoryByDateDesc(data);
    },
    enabled: !!traineeId,
  });
};

const orderEmploymentHistoryByDateDesc = (data: EmploymentHistory[]): EmploymentHistory[] => {
  return data.sort((a, b) => b.startDate.getTime() - a.startDate.getTime());
};
