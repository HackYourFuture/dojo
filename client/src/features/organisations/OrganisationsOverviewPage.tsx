import { Box, Button, Container, Stack, Typography } from '@mui/material';
import { Suspense, lazy, useState } from 'react';

import AddIcon from '@mui/icons-material/Add';
import { AddOrganisationDialog } from './components/AddOrganisationDialog';
import { ExportCsvButton } from '../../components/ExportCsvButton';
import { Loader } from '../../components/Loader';
import { MapViewToggle } from '../../components/map/MapViewToggle';
import { OrganisationFilterBar } from './components/OrganisationFilterBar';
import { OrganisationFilters } from './Organisation';
import { OrganisationList } from './components/OrganisationList';
import { SuccessMessageSnackbar } from '../../components/SuccessMessageSnackbar';
import { exportContactPersons, exportOrganisations } from './api/api';
import { useDebounce } from '../../hooks/useDebounce';
import { usePageTitle } from '../../hooks/usePageTitle';
import { useNavigate, useSearchParams } from 'react-router';

// Leaflet and MapLibre are big, so they load only when the map is opened.
const OrganisationMap = lazy(() => import('./map/OrganisationMap'));

/** The organisations page, with the organisations that match the filters in the URL in a table or on a map. */
const OrganisationsOverviewPage = () => {
  usePageTitle('Organisations');

  const navigate = useNavigate();
  const [isAddDialogOpen, setIsAddDialogOpen] = useState(false);
  const [searchParams] = useSearchParams();
  const filters: OrganisationFilters = {
    q: searchParams.get('q') ?? '',
    status: searchParams.getAll('status'),
    responsibleId: searchParams.getAll('responsibleId'),
    partnership: searchParams.getAll('partnership'),
    province: searchParams.getAll('province'),
  };
  // Searched once the typing stops, not at every key.
  const q = useDebounce(filters.q, 300);
  const isMap = searchParams.get('view') === 'map';

  return (
    <Container fixed>
      <Box sx={{ p: 2 }}>
        <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 2 }}>
          <Typography variant="h4">Organisations</Typography>
          <Stack direction="row" sx={{ alignItems: 'center', gap: 2 }}>
            <MapViewToggle isMap={isMap} />
            <ExportCsvButton
              exports={[
                { label: 'Organisations', download: () => exportOrganisations({ ...filters, q }) },
                { label: 'Contacts', download: () => exportContactPersons({ ...filters, q }) },
              ]}
            />
            <Button variant="contained" startIcon={<AddIcon />} onClick={() => setIsAddDialogOpen(true)}>
              Add Organisation
            </Button>
          </Stack>
        </Stack>
        <OrganisationFilterBar filters={filters} />
        {isMap ? (
          <Suspense fallback={<Loader />}>
            <OrganisationMap filters={{ ...filters, q }} />
          </Suspense>
        ) : (
          // The list has no view in the URL, so every parameter is a filter.
          <OrganisationList filters={{ ...filters, q }} isFiltered={searchParams.size > 0} />
        )}
      </Box>

      <SuccessMessageSnackbar />
      <AddOrganisationDialog
        isOpen={isAddDialogOpen}
        handleClose={() => setIsAddDialogOpen(false)}
        onCreated={(organisation) => navigate(organisation.profilePath)}
      />
    </Container>
  );
};

export default OrganisationsOverviewPage;
