import { LinearProgress, Typography } from '@mui/material';

import { ClusterMap } from '../../../components/map/ClusterMap';
import { ErrorBox } from '../../../components/ErrorBox';
import { OrganisationFilters } from '../Organisation';
import OrganisationMarker from './OrganisationMarker';
import { useGetAllOrganisations } from './useGetAllOrganisations';

interface OrganisationMapProps {
  filters: OrganisationFilters;
}

/** Every organisation that matches the filters on a map, at its city, grouped where they are close together. */
const OrganisationMap = ({ filters }: OrganisationMapProps) => {
  const { data, error, isError, isPending, isPlaceholderData } = useGetAllOrganisations(filters);
  const total = data?.totalElements ?? 0;
  const withoutCity = data?.items.filter((organisation) => organisation.city === null).length ?? 0;

  return (
    <>
      <Typography variant="body2" sx={{ color: 'text.secondary' }}>
        {data ? `${total} ${total === 1 ? 'organisation' : 'organisations'}` : ' '}
        {withoutCity > 0 && ` · ${withoutCity} not on the map (no city)`}
      </Typography>
      <LinearProgress
        sx={{ height: 2, mt: 0.5, mb: 1.5, visibility: isPending || isPlaceholderData ? 'visible' : 'hidden' }}
      />
      {isError && <ErrorBox errorMessage={error.message} sx={{ mt: 0, mb: 1.5 }} />}
      <ClusterMap>
        {data?.items.map(
          (organisation) =>
            organisation.city && (
              <OrganisationMarker key={organisation.id} organisation={organisation} city={organisation.city} />
            )
        )}
      </ClusterMap>
    </>
  );
};

// The default export lets the organisations page load the map, Leaflet and MapLibre only when it is opened.
export default OrganisationMap;
