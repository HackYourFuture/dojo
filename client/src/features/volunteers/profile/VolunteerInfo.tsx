import { Dispatch, SetStateAction } from 'react';
import { FieldRow, PROFILE_DOUBLE_FIELD_WIDTH, ProfileSection } from '../../../components/profile/ProfileSection';
import { VolunteerAssignmentType, volunteerAssignmentTypeLabels } from '../VolunteerAssignmentType';
import { VolunteerExpertise, volunteerExpertiseLabels } from '../VolunteerExpertise';
import { VolunteerStatus, volunteerStatusLabels } from '../VolunteerStatus';
import { VolunteerType, volunteerTypeLabels } from '../VolunteerType';
import { genderOptions, pronounOptions } from '../../../data/types/Person';

import { OrganisationAutocomplete } from '../../organisations/components/OrganisationAutocomplete';
import { OrganisationLogo } from '../../../components/OrganisationLogo';
import { ProfileMultiSelect } from '../../../components/profile/ProfileMultiSelect';
import { ProfileNotes } from '../../../components/profile/ProfileNotes';
import { ProfileSelect } from '../../../components/profile/ProfileSelect';
import { ProfileTextField } from '../../../components/profile/ProfileTextField';
import { ProfileValue } from '../../../components/profile/ProfileValue';
import { PROFILE_FIELD_WIDTH, profileInputStyle } from '../../../components/profile/fieldStyles';
import { Box, Checkbox, FormControlLabel, Link, Stack, Typography } from '@mui/material';
import { Link as RouterLink } from 'react-router';
import { Volunteer } from '../Volunteer';
import { VolunteerAssignments } from '../assignments/VolunteerAssignments';
import { createFieldChangeHandlers } from '../../../components/profile/fieldChangeHandlers';

// The rows are four fields wide, and a wide field takes two of them, so the fields line up in columns.
const doubleFieldStyle = { width: PROFILE_DOUBLE_FIELD_WIDTH };

// At least two fields wide, and no wider than the other profile lists, so it does not stretch across a wide screen.
const assignmentsStyle = { flex: 1, minWidth: PROFILE_DOUBLE_FIELD_WIDTH, maxWidth: '70ch' };

// The options of the status dropdown.
const statusOptions = Object.values(VolunteerStatus).map((status) => ({
  label: volunteerStatusLabels[status],
  value: status,
}));

interface VolunteerInfoProps {
  volunteer: Volunteer;
  setVolunteer: Dispatch<SetStateAction<Volunteer>>;
  isEditing: boolean;
}

/** The overview tab: the volunteer's details, volunteering, work and notes, edited with the profile, and the assignments. */
const VolunteerInfo = ({ volunteer, setVolunteer, isEditing }: VolunteerInfoProps) => {
  const { handleValueChange, handleTextChange } = createFieldChangeHandlers(setVolunteer);

  return (
    <Stack spacing={4} useFlexGap>
      <ProfileSection>
        <FieldRow>
          <ProfileTextField
            name="firstName"
            label="First name"
            placeholder="Jane"
            value={volunteer.firstName}
            isEditing={isEditing}
            onChange={handleTextChange}
          />
          <ProfileTextField
            name="lastName"
            label="Last name"
            placeholder="Roe"
            value={volunteer.lastName}
            isEditing={isEditing}
            onChange={handleTextChange}
          />
          <ProfileSelect
            name="status"
            label="Status"
            options={statusOptions}
            value={volunteer.status}
            isEditing={isEditing}
            onChange={handleValueChange}
          />
        </FieldRow>
        <FieldRow>
          <ProfileSelect
            name="gender"
            label="Gender"
            options={genderOptions}
            value={volunteer.gender}
            nullable
            isEditing={isEditing}
            onChange={handleValueChange}
          />
          <ProfileSelect
            name="pronouns"
            label="Pronouns"
            options={pronounOptions}
            value={volunteer.pronouns}
            nullable
            isEditing={isEditing}
            onChange={handleValueChange}
          />
          {isEditing ? (
            <FormControlLabel
              label={
                <>
                  Remote{' '}
                  <Typography component="span" variant="caption" sx={{ color: 'text.secondary' }}>
                    (outside NL)
                  </Typography>
                </>
              }
              control={
                <Checkbox
                  name="isRemote"
                  checked={volunteer.isRemote}
                  onChange={(event) => handleValueChange('isRemote', event.target.checked)}
                />
              }
              // As wide as a field, on the line of the inputs beside it.
              sx={{ width: PROFILE_FIELD_WIDTH, height: 40, alignSelf: 'flex-end' }}
            />
          ) : (
            <ProfileValue label="Remote (outside NL)" value={volunteer.isRemote ? 'Yes' : 'No'} />
          )}
        </FieldRow>
      </ProfileSection>

      <ProfileSection title="Volunteering">
        {/* The fields take the first two columns and the assignments start at the third, or wrap below the fields. */}
        <FieldRow>
          <Stack spacing={2} useFlexGap>
            <ProfileMultiSelect
              name="volunteerTypes"
              label="Volunteer types"
              options={Object.values(VolunteerType)}
              value={volunteer.volunteerTypes}
              getOptionLabel={(type) => volunteerTypeLabels[type]}
              isEditing={isEditing}
              onChange={handleValueChange}
              sx={doubleFieldStyle}
            />
            <ProfileMultiSelect
              name="expertise"
              label="Expertise"
              options={Object.values(VolunteerExpertise)}
              value={volunteer.expertise}
              getOptionLabel={(expertise) => volunteerExpertiseLabels[expertise]}
              isEditing={isEditing}
              onChange={handleValueChange}
              sx={doubleFieldStyle}
            />
            <ProfileMultiSelect
              name="rolePreferences"
              label="Role preferences"
              options={Object.values(VolunteerAssignmentType)}
              value={volunteer.rolePreferences}
              getOptionLabel={(assignmentType) => volunteerAssignmentTypeLabels[assignmentType]}
              isEditing={isEditing}
              onChange={handleValueChange}
              sx={doubleFieldStyle}
            />
          </Stack>
          <Box sx={assignmentsStyle}>
            <VolunteerAssignments volunteerId={volunteer.id} />
          </Box>
        </FieldRow>
      </ProfileSection>

      <ProfileSection title="Work">
        <FieldRow>
          {isEditing ? (
            <OrganisationAutocomplete
              label="Company"
              size="small"
              placeholder="Acme B.V."
              value={volunteer.organisation}
              onChange={(organisation) => setVolunteer((prevVolunteer) => ({ ...prevVolunteer, organisation }))}
              sx={{ ...profileInputStyle, ...doubleFieldStyle }}
            />
          ) : (
            <ProfileValue
              label="Company"
              value={
                volunteer.organisation && (
                  <Box
                    component="span"
                    sx={{ display: 'inline-flex', alignItems: 'center', gap: 1, verticalAlign: 'top' }}
                  >
                    <OrganisationLogo
                      src={volunteer.organisation.thumbnailUrl}
                      name={volunteer.organisation.name}
                      size={24}
                    />
                    <Link component={RouterLink} to={volunteer.organisation.profilePath} color="textPrimary">
                      {volunteer.organisation.name}
                    </Link>
                  </Box>
                )
              }
              sx={doubleFieldStyle}
            />
          )}
          <ProfileTextField
            name="jobRole"
            label="Job role"
            placeholder="Senior Developer"
            value={volunteer.jobRole}
            isEditing={isEditing}
            onChange={handleTextChange}
            sx={doubleFieldStyle}
          />
        </FieldRow>
      </ProfileSection>

      <ProfileNotes
        title="Notes"
        name="notes"
        value={volunteer.notes}
        isEditing={isEditing}
        onChange={handleTextChange}
      />
    </Stack>
  );
};

export default VolunteerInfo;
