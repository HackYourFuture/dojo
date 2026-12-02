import { LinearProgress, Typography } from '@mui/material';

import { ListLoader } from '../../../components/ListLoader';
import { OrganisationFilters } from '../Organisation';
import { OrganisationsTable } from './OrganisationsTable';
import { useGetOrganisations } from '../data/organisation-queries';

interface OrganisationListProps {
  filters: OrganisationFilters;
  // Picks the text shown when there are no organisations.
  isFiltered: boolean;
}

/** The organisations that match the filters in a table, loading the next page at the end of the list. */
export const OrganisationList = ({ filters, isFiltered }: OrganisationListProps) => {
  const organisationsQuery = useGetOrganisations(filters);
  const { data, isPlaceholderData } = organisationsQuery;

  return (
    <>
      <Typography variant="body2" sx={{ color: 'text.secondary' }}>
        {data ? `${data.total} ${data.total === 1 ? 'organisation' : 'organisations'}` : ' '}
      </Typography>
      <LinearProgress sx={{ height: 2, mt: 0.5, mb: 1.5, visibility: isPlaceholderData ? 'visible' : 'hidden' }} />
      {data &&
        (data.items.length > 0 ? (
          <OrganisationsTable organisations={data.items} />
        ) : (
          <Typography sx={{ color: 'text.secondary' }}>
            {isFiltered ? 'No organisations match these filters.' : 'No organisations yet.'}
          </Typography>
        ))}

      <ListLoader query={organisationsQuery} />
    </>
  );
};
