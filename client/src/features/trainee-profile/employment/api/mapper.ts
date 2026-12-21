import { EmploymentHistoryRequest, EmploymentHistoryResponse } from './types';

import { EmploymentHistory } from '../models/employment-history';
import { mapOrganisationReferenceToDomain } from '../../../organisations/api/mapper';
import { toISODateString } from '../../../../data/dates';

export const mapEmploymentHistoryToDomain = (employment: EmploymentHistoryResponse): EmploymentHistory => {
  return {
    id: employment.id,
    type: employment.type,
    organisation: employment.organisation ? mapOrganisationReferenceToDomain(employment.organisation) : null,
    companyName: employment.companyName,
    role: employment.role,
    startDate: new Date(employment.startDate),
    endDate: employment.endDate ? new Date(employment.endDate) : null,
    feeCollected: employment.feeCollected,
    feeAmount: employment.feeAmount,
    comments: employment.comments,
  };
};

export const mapDomainToEmploymentHistoryRequest = (employment: EmploymentHistory): EmploymentHistoryRequest => {
  return {
    type: employment.type,
    organisationId: employment.organisation?.id ?? null,
    role: employment.role,
    startDate: toISODateString(employment.startDate),
    endDate: employment.endDate ? toISODateString(employment.endDate) : null,
    feeCollected: employment.feeCollected,
    feeAmount: employment.feeCollected ? employment.feeAmount : null,
    comments: employment.comments || null,
  };
};
