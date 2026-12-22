import { Badge, Box, Stack, Tab } from '@mui/material';
import { EDITABLE_VOLUNTEER_FIELDS, EditableVolunteerField, Volunteer, VolunteerChanges } from '../Volunteer';

import { ContactFields } from '../../../components/profile/ContactFields';
import InteractionsInfo from '../../interactions/InteractionsInfo';
import { InteractionsTabLabel } from '../../interactions/components/InteractionsTabLabel';
import { ProfileButtons } from '../../../components/profile/ProfileButtons';
import { ProfileMentorships } from '../../mentorships/components/ProfileMentorships';
import { ProfileSection } from '../../../components/profile/ProfileSection';
import { ProfileTabBar } from '../../../components/profile/ProfileTabBar';
import { VolunteerActions } from './VolunteerActions';
import VolunteerHeader from './VolunteerHeader';
import VolunteerInfo from './VolunteerInfo';
import { createFieldChangeHandlers } from '../../../components/profile/fieldChangeHandlers';
import { tabCountBadgeStyle } from '../../../components/profile/fieldStyles';
import { useGetProfileMentorships } from '../../mentorships/data/mentorship-queries';
import { usePageTitle } from '../../../hooks/usePageTitle';
import { useProfileSave } from '../../../hooks/useProfileSave';
import { useProfileTab } from '../../../hooks/useProfileTab';
import { useState } from 'react';
import { useUpdateVolunteer } from '../data/mutations';

// Lists are compared by their items, which are in the order the server keeps them in, and the organisation by id.
const comparableValue = (volunteer: Volunteer, field: EditableVolunteerField) => {
  if (field === 'organisation') {
    return volunteer.organisation?.id ?? null;
  }
  const value = volunteer[field];
  return Array.isArray(value) ? value.join() : value;
};

// The fields that were changed while editing, with their new values.
const getChangedFields = (original: Volunteer, edited: Volunteer): VolunteerChanges => {
  const changedFields = EDITABLE_VOLUNTEER_FIELDS.filter(
    (field) => comparableValue(original, field) !== comparableValue(edited, field)
  );
  return Object.fromEntries(changedFields.map((field) => [field, edited[field]]));
};

// The open tab is in the URL, and Slack links to the interactions tab by name.
const TABS = ['overview', 'contact', 'mentorships', 'interactions'];

interface VolunteerProfileProps {
  volunteer: Volunteer;
}

/** The volunteer profile: the header, the tabs and the content of the active tab. */
const VolunteerProfile = ({ volunteer }: VolunteerProfileProps) => {
  const [activeTab, setActiveTab] = useProfileTab(volunteer.profilePath, TABS);
  const [isEditMode, setIsEditMode] = useState(false);
  // A copy of the volunteer with the changes made while editing.
  const [editedVolunteer, setEditedVolunteer] = useState<Volunteer>(volunteer);
  const { isPending: isSaveLoading, mutate: updateVolunteer } = useUpdateVolunteer(volunteer.id);

  const { saveChanges, saveResultSnackbar } = useProfileSave('Volunteer', updateVolunteer);
  const mentorshipsQuery = useGetProfileMentorships('volunteer', volunteer.id);
  // Counted over the loaded mentorships, which are all of them for any volunteer. Undefined while they load.
  const activeMentorshipCount = mentorshipsQuery.data?.items.filter((mentorship) => !mentorship.isEnded).length;
  usePageTitle(volunteer.displayName);

  // Starts editing, or saves the changes while editing.
  const onClickEditButton = () => {
    if (!isEditMode) {
      // A colleague's change may have been loaded since the page opened, so start from the latest data.
      setEditedVolunteer(volunteer);
      setIsEditMode(true);
      return;
    }

    saveChanges(getChangedFields(volunteer, editedVolunteer), () => setIsEditMode(false));
  };

  // Stops editing and drops the changes.
  const onCancelEdit = () => {
    setIsEditMode(false);
  };

  // For the contact tab, which has only text fields.
  const { handleTextChange } = createFieldChangeHandlers(setEditedVolunteer);

  return (
    // The tabs have no padding of their own, so everything lines up with the header.
    <Box sx={{ paddingX: 8, bgcolor: 'background.default' }}>
      <Stack spacing={1} useFlexGap sx={{ paddingTop: 3 }}>
        <VolunteerHeader volunteer={volunteer}>
          <ProfileButtons
            activeTab={activeTab}
            isEditMode={isEditMode}
            isSaving={isSaveLoading}
            onClickEditButton={onClickEditButton}
            onCancel={onCancelEdit}
            actions={<VolunteerActions volunteerId={volunteer.id} name={volunteer.displayName} />}
          />
        </VolunteerHeader>
        <ProfileTabBar activeTab={activeTab} onTabChange={setActiveTab}>
          <Tab label="Overview" value="overview" />
          <Tab label="Contact" value="contact" />
          <Tab
            label={
              <Box sx={{ display: 'flex', alignItems: 'center', gap: 1 }}>
                Mentorships
                <Badge badgeContent={activeMentorshipCount} showZero sx={tabCountBadgeStyle} />
              </Box>
            }
            value="mentorships"
          />
          <Tab label={<InteractionsTabLabel profileType="volunteer" profileId={volunteer.id} />} value="interactions" />
        </ProfileTabBar>
      </Stack>
      {saveResultSnackbar}

      <Box sx={{ paddingY: 3 }}>
        {activeTab === 'overview' && (
          <VolunteerInfo
            volunteer={isEditMode ? editedVolunteer : volunteer}
            setVolunteer={setEditedVolunteer}
            isEditing={isEditMode}
          />
        )}
        {activeTab === 'contact' && (
          <ProfileSection>
            <ContactFields
              contact={isEditMode ? editedVolunteer : volunteer}
              isEditing={isEditMode}
              onChange={handleTextChange}
            />
          </ProfileSection>
        )}
        {activeTab === 'mentorships' && <ProfileMentorships profileType="volunteer" profileId={volunteer.id} />}
        {activeTab === 'interactions' && <InteractionsInfo profileType="volunteer" profileId={volunteer.id} />}
      </Box>
    </Box>
  );
};

export default VolunteerProfile;
