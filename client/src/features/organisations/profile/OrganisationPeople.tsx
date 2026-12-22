import { Stack, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, Typography } from '@mui/material';

import { LinkTableRow } from '../../../components/LinkTableRow';
import { OrganisationTrainee, OrganisationVolunteer } from '../Organisation';
import { PersonAvatar } from '../../../components/PersonAvatar';
import { ProfileSection } from '../../../components/profile/ProfileSection';

interface PeopleSectionProps {
  title: string;
  emptyText: string;
  // Only trainees have a period, which gets a column of its own.
  people: (OrganisationVolunteer & { startYear?: number; endYear?: number | null })[];
  showPeriod?: boolean;
}

// A list of people in a table, where a row opens the person's profile.
const PeopleSection = ({ title, emptyText, people, showPeriod = false }: PeopleSectionProps) => (
  <ProfileSection title={title}>
    {people.length === 0 ? (
      <Typography sx={{ color: 'text.secondary', paddingX: 2, paddingY: 3, bgcolor: 'background.paper' }}>
        {emptyText}
      </Typography>
    ) : (
      <TableContainer sx={{ bgcolor: 'background.paper' }}>
        <Table size="small" aria-label={`${title.toLowerCase()} table`}>
          <TableHead>
            <TableRow>
              <TableCell width="50%">Name</TableCell>
              <TableCell width="50%">Job title</TableCell>
              {showPeriod && <TableCell>Period</TableCell>}
            </TableRow>
          </TableHead>
          <TableBody>
            {people.map((person) => (
              <LinkTableRow key={person.id} to={person.profilePath}>
                <TableCell>
                  <Stack direction="row" sx={{ alignItems: 'center', gap: 1, overflowWrap: 'anywhere' }}>
                    <PersonAvatar src={person.thumbnailUrl} size={32} />
                    {person.name}
                  </Stack>
                </TableCell>
                <TableCell sx={{ overflowWrap: 'anywhere' }}>{person.jobTitle ?? '—'}</TableCell>
                {showPeriod && (
                  <TableCell sx={{ whiteSpace: 'nowrap' }}>
                    {person.startYear} – {person.endYear ?? 'Present'}
                  </TableCell>
                )}
              </LinkTableRow>
            ))}
          </TableBody>
        </Table>
      </TableContainer>
    )}
  </ProfileSection>
);

interface OrganisationPeopleProps {
  trainees: OrganisationTrainee[];
  volunteers: OrganisationVolunteer[];
}

/** The trainees who work or worked at the organisation and its volunteers, next to the contacts. */
export const OrganisationPeople = ({ trainees, volunteers }: OrganisationPeopleProps) => (
  <Stack spacing={4} useFlexGap sx={{ flex: '1 1 24rem', minWidth: 0 }}>
    <PeopleSection title="Alumni" emptyText="No alumni have worked here" people={trainees} showPeriod />
    <PeopleSection title="Volunteers" emptyText="No volunteers work here" people={volunteers} />
  </Stack>
);
