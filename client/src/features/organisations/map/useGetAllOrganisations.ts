import { keepPreviousData, useQuery } from '@tanstack/react-query';

import { OrganisationFilters } from '../Organisation';
import { getOrganisationSummaries } from '../api/api';
import { organisationKeys } from '../data/keys';

// The largest page the API gives, far more organisations than HYF has, so one page holds them all.
const MAX_PAGE_SIZE = 5000;

/** A React Query hook that fetches every organisation that matches the filters at once, for the map. */
export const useGetAllOrganisations = (filters: OrganisationFilters) => {
  return useQuery({
    // Under the list's key, so the reset after deleting an organisation refreshes the map too.
    queryKey: [...organisationKeys.list(), 'all', filters],
    queryFn: () => getOrganisationSummaries(0, filters, MAX_PAGE_SIZE),
    // The map keeps its markers while the next filter loads.
    placeholderData: keepPreviousData,
  });
};
