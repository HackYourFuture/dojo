import { EditableVolunteerField } from '../Volunteer';
import { Gender } from '../../../data/types/Person';
import { OrganisationReferenceResponse } from '../../organisations/api/types';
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
  organisation: OrganisationReferenceResponse | null;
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

// A merge patch: every field that is sent is stored, and null clears it. The organisation is sent as its id.
export type UpdateVolunteerRequest = {
  [Field in Exclude<EditableVolunteerField, 'organisation'>]?: VolunteerResponse[Field] | null;
} & { organisationId?: string | null };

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
