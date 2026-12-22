import { City } from '../geo/models/city';
import { TraineeReference } from '../../data/types/Trainee';
import { VolunteerReference } from '../volunteers/Volunteer';

// Where the partnership with the organisation stands.
export enum OrganisationStatus {
  Active = 'ACTIVE',
  Inactive = 'INACTIVE',
  NeverEngaged = 'NEVER_ENGAGED',
}

// What the organisation can offer HYF.
export enum PartnershipType {
  Volunteer = 'VOLUNTEER',
  Funding = 'FUNDING',
  Employment = 'EMPLOYMENT',
  Events = 'EVENTS',
}

// A user responsible for the organisation.
export interface Responsible {
  readonly id: string;
  name: string;
  thumbnailUrl: string | null;
}

// The filters of the organisations list, named as in its URL and the API.
export interface OrganisationFilters {
  q: string;
  status: string[];
  responsibleId: string[];
  partnership: string[];
  province: string[];
}

export interface OrganisationSummary {
  readonly id: string;
  name: string;
  profilePath: string;
  thumbnailUrl: string | null;
  websiteUrl: string | null;
  linkedinUrl: string | null;
  city: City | null;
  status: OrganisationStatus;
  partnershipTypes: PartnershipType[];
  // The primary responsible comes first.
  responsibles: Responsible[];
}

// A trainee with a job or internship at the organisation.
export interface OrganisationTrainee extends TraineeReference {
  // Of their latest job or internship there.
  jobTitle: string;
  // The year they first started there.
  startYear: number;
  // The year they last worked there, null while they still do.
  endYear: number | null;
}

// A volunteer who works at the organisation.
export interface OrganisationVolunteer extends VolunteerReference {
  jobTitle: string | null;
}

export interface Organisation extends OrganisationSummary {
  pictureUrl: string | null;
  notes: string | null;
  trainees: OrganisationTrainee[];
  volunteers: OrganisationVolunteer[];
}

// An organisation as another record refers to it.
export interface OrganisationReference {
  readonly id: string;
  name: string;
  profilePath: string;
  thumbnailUrl: string | null;
}

// The fields of the profile that can be edited.
export const EDITABLE_ORGANISATION_FIELDS = [
  'name',
  'status',
  'city',
  'websiteUrl',
  'linkedinUrl',
  'partnershipTypes',
  'responsibles',
  'notes',
] as const;

export type EditableOrganisationField = (typeof EDITABLE_ORGANISATION_FIELDS)[number];

export type OrganisationChanges = Partial<Pick<Organisation, EditableOrganisationField>>;

// The fields of the add dialog, where the optional text is empty until it is filled in.
export interface NewOrganisation {
  name: string;
  status: OrganisationStatus;
  city: City | null;
  websiteUrl: string;
  linkedinUrl: string;
}
