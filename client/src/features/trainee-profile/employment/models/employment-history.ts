import { OrganisationReference } from '../../../organisations/Organisation';

export interface EmploymentHistory {
  readonly id: string;
  type: EmploymentType;
  // The employer.
  organisation: OrganisationReference | null;
  // The organisation's name, or the old text while there is no link.
  companyName: string;
  role: string;
  startDate: Date;
  endDate: Date | null;
  feeCollected: boolean;
  feeAmount: number | null;
  comments: string | null;
}

export enum EmploymentType {
  Internship = 'INTERNSHIP',
  Job = 'JOB',
}
