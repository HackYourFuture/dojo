import { LinearProgress, Typography } from '@mui/material';

import { ClusterMap } from '../../../components/map/ClusterMap';
import { ErrorBox } from '../../../components/ErrorBox';
import { TraineeFilters } from '../models/trainee-summary';
import TraineeMarker from './TraineeMarker';
import { useGetAllTrainees } from './useGetAllTrainees';

interface TraineeMapProps {
  filters: TraineeFilters;
}

/** Every trainee that matches the filters on a map, at their city, grouped where they are close together. */
const TraineeMap = ({ filters }: TraineeMapProps) => {
  const { data, error, isError, isPending, isPlaceholderData } = useGetAllTrainees(filters);
  const total = data?.totalElements ?? 0;
  const withoutCity = data?.items.filter((trainee) => trainee.city === null).length ?? 0;

  return (
    <>
      <Typography variant="body2" sx={{ color: 'text.secondary' }}>
        {data ? `${total} ${total === 1 ? 'trainee' : 'trainees'}` : ' '}
        {withoutCity > 0 && ` · ${withoutCity} not on the map (no city)`}
      </Typography>
      <LinearProgress
        sx={{ height: 2, mt: 0.5, mb: 1.5, visibility: isPending || isPlaceholderData ? 'visible' : 'hidden' }}
      />
      {isError && <ErrorBox errorMessage={error.message} sx={{ mt: 0, mb: 1.5 }} />}
      <ClusterMap>
        {data?.items.map(
          (trainee) => trainee.city && <TraineeMarker key={trainee.id} trainee={trainee} city={trainee.city} />
        )}
      </ClusterMap>
    </>
  );
};

// The default export lets the trainees page load the map, Leaflet and MapLibre only when it is opened.
export default TraineeMap;
