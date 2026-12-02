import { Link, Typography } from '@mui/material';
import { Marker, Popup, Tooltip } from 'react-leaflet';

import { City } from '../../geo/models/city';
import { CityLabel } from '../../geo/components/CityLabel';
import { OrganisationSummary } from '../Organisation';
import { Link as RouterLink } from 'react-router';
import { icon } from 'leaflet';
import { memo } from 'react';
import organisationIcon from './organisation.svg';
import { organisationStatusLabels } from '../utils/organisationStatus';
import { partnershipTypeLabels } from '../utils/partnershipTypes';

interface OrganisationMarkerProps {
  organisation: OrganisationSummary;
  city: City;
}

/** An organisation's logo at its city on the map, with its name and status on hover, and more on click. */
const OrganisationMarker = ({ organisation, city }: OrganisationMarkerProps) => (
  <Marker
    position={[city.coordinates.lat, city.coordinates.lon]}
    icon={icon({
      iconUrl: organisation.thumbnailUrl ?? organisationIcon,
      iconSize: [32, 32],
      popupAnchor: [0, -16],
      tooltipAnchor: [0, 16],
      className: 'map-marker',
    })}
    alt={organisation.name}
  >
    {/* Below the logo, where it doesn't cover the popup. */}
    <Tooltip direction="bottom">
      {organisation.name}
      <br />
      {organisationStatusLabels[organisation.status]}
    </Tooltip>
    <Popup>
      <Typography variant="subtitle2">{organisation.name}</Typography>
      <Typography variant="body2" sx={{ color: 'text.secondary' }}>
        {organisationStatusLabels[organisation.status]}
      </Typography>
      {organisation.partnershipTypes.length > 0 && (
        <Typography variant="body2" sx={{ color: 'text.secondary' }}>
          {organisation.partnershipTypes.map((type) => partnershipTypeLabels[type]).join(', ')}
        </Typography>
      )}
      <Typography variant="body2" sx={{ color: 'text.secondary' }}>
        <CityLabel city={city} />
      </Typography>
      <Link component={RouterLink} to={organisation.profilePath} variant="body2">
        Open profile
      </Link>
    </Popup>
  </Marker>
);

// A new position or icon re-adds the marker to its group, which closes a fanned-out group, so it only renders when
// the organisation changes. React Query keeps an unchanged organisation the same object.
export default memo(OrganisationMarker);
