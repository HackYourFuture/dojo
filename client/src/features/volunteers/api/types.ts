import { EditableVolunteerField } from '../Volunteer';
import { Gender } from '../../../data/types/Person';
import { VolunteerAssignmentType } from '../VolunteerAssignmentType';
import { VolunteerExpertise } from '../VolunteerExpertise';
import { VolunteerStatus } from '../VolunteerStatus';
import { VolunteerType } from '../VolunteerType';

export interface VolunteerSummaryResponse {
  id: string;
  displayName: string;
  profilePath: string;
  thumbnailUrl: string | null;
  status: VolunteerStatus;
  companyName: string | null;
  jobRole: string | null;
  email: string;
  githubHandle: string | null;
  slackId: string | null;
  linkedinUrl: string | null;
  volunteerTypes: VolunteerType[];
  expertise: VolunteerExpertise[];
  rolePreferences: VolunteerAssignmentType[];
  activeMentorshipCount: number;
}

// Without the active mentorship count, which the API only works out for the list.
export interface VolunteerResponse extends Omit<VolunteerSummaryResponse, 'activeMentorshipCount'> {
  pictureUrl: string | null;
  firstName: string;
  lastName: string;
  gender: Gender | null;
  pronouns: string | null;
  isRemote: boolean;
  phone: string | null;
  notes: string | null;
}

// A merge patch: every field that is sent is stored, and null clears it.
export type UpdateVolunteerRequest = {
  [Field in EditableVolunteerField]?: VolunteerResponse[Field] | null;
};

export type CreateVolunteerRequest = Pick<
  VolunteerResponse,
  | 'firstName'
  | 'lastName'
  | 'gender'
  | 'isRemote'
  | 'email'
  | 'phone'
  | 'status'
  | 'volunteerTypes'
  | 'expertise'
  | 'rolePreferences'
>;
