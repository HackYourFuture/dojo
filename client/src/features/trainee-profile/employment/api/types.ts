import { EmploymentType } from '../models/employment-history';
import { OrganisationReferenceResponse } from '../../../organisations/api/types';

export interface EmploymentHistoryRequest {
  type: EmploymentType;
  organisationId: string | null; // Required by the API
  role: string;
  startDate: string; // YYYY-MM-DD
  endDate: string | null; // YYYY-MM-DD
  feeCollected: boolean;
  feeAmount: number | null;
  comments: string | null;
}

export interface GitHubContributionDay {
  date: string; // YYYY-MM-DD
  count: number;
  level: number; // GitHub's shade of the day, from 0 for no contributions to 4 for the most
}

export interface GitHubContributionWeek {
  firstDay: string; // YYYY-MM-DD
  days: GitHubContributionDay[];
}

export interface GitHubContributionsResponse {
  total: number;
  weeks: GitHubContributionWeek[]; // Oldest first
}

export interface EmploymentHistoryResponse {
  id: string;
  type: EmploymentType;
  organisation: OrganisationReferenceResponse | null;
  companyName: string;
  role: string;
  startDate: string;
  endDate: string | null;
  feeCollected: boolean;
  feeAmount: number | null;
  comments: string | null;
}
