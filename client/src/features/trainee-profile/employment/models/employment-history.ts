import { OrganisationReference } from '../../../organisations/Organisation';

export interface EmploymentHistory {
  readonly id: string;
  type: EmploymentType;
  // The employer. Some old jobs have none.
  organisation: OrganisationReference | null;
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
