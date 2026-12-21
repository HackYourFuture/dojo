import { ChangeEvent, useState } from 'react';
import { NewOrganisation, Organisation, OrganisationStatus } from '../Organisation';
import { SelectChangeEvent, Stack, TextField } from '@mui/material';

import { City } from '../../geo/models/city';
import { CityAutocomplete } from '../../geo/components/CityAutocomplete';
import { DropdownSelect } from '../../../components/DropdownSelect';
import { FormDialog } from '../../../components/FormDialog';
import { nameValidationError } from '../../../data/text';
import { organisationStatusOptions } from '../utils/organisationStatus';
import { useCreateOrganisation } from '../data/mutations';

interface AddOrganisationDialogProps {
  isOpen: boolean;
  // What the form starts with, instead of empty fields.
  initialValues?: Partial<NewOrganisation>;
  handleClose: () => void;
  onCreated: (organisation: Organisation) => void;
}

const INITIAL_STATE: NewOrganisation = {
  name: '',
  status: OrganisationStatus.Active,
  city: null,
  websiteUrl: '',
  linkedinUrl: '',
};

/** The dialog to add an organisation. */
export const AddOrganisationDialog = ({
  isOpen,
  initialValues,
  handleClose,
  onCreated,
}: AddOrganisationDialogProps) => {
  const { mutate: createOrganisation, isPending, error: submitError, reset } = useCreateOrganisation();

  const [formState, setFormState] = useState<NewOrganisation>({ ...INITIAL_STATE, ...initialValues });
  const [nameError, setNameError] = useState<string | null>(null);

  // Also forgets the error of the last attempt, so it is not shown the next time the dialog opens.
  const onClose = () => {
    setFormState(INITIAL_STATE);
    setNameError(null);
    reset();
    handleClose();
  };

  const handleTextChange = (event: ChangeEvent<HTMLInputElement>) => {
    const { name, value } = event.target;
    if (name === 'name') {
      setNameError(null);
    }
    setFormState((prevState) => ({ ...prevState, [name]: value }));
  };

  const handleStatusChange = (event: SelectChangeEvent<string>) => {
    setFormState((prevState) => ({ ...prevState, status: event.target.value as OrganisationStatus }));
  };

  const handleCityChange = (city: City | null) => {
    setFormState((prevState) => ({ ...prevState, city }));
  };

  const handleSubmit = () => {
    // The server checks the other fields, and its message is shown below the form.
    const error = nameValidationError(formState.name);
    if (error) {
      setNameError(error);
      return;
    }

    createOrganisation(formState, {
      onSuccess: (organisation) => {
        onClose();
        onCreated(organisation);
      },
    });
  };

  return (
    <FormDialog
      isOpen={isOpen}
      title="New organisation"
      submitLabel="Create"
      isSaving={isPending}
      error={submitError && `An error occurred while creating the organisation: ${submitError.message || 'unknown'}`}
      onClose={onClose}
      onSubmit={handleSubmit}
    >
      <TextField
        required
        disabled={isPending}
        id="name"
        name="name"
        label="Name"
        value={formState.name}
        onChange={handleTextChange}
        error={!!nameError}
        helperText={nameError}
        slotProps={{ htmlInput: { maxLength: 200 } }}
      />
      <Stack direction="row" spacing={2}>
        <DropdownSelect
          id="organisationStatus"
          name="status"
          label="Status"
          options={organisationStatusOptions}
          disabled={isPending}
          value={formState.status}
          onChange={handleStatusChange}
        />
        <CityAutocomplete
          id="city"
          label="City"
          placeholder="Amsterdam"
          disabled={isPending}
          value={formState.city}
          onChange={handleCityChange}
          sx={{ flex: 1 }}
        />
      </Stack>
      <TextField
        disabled={isPending}
        id="websiteUrl"
        name="websiteUrl"
        label="Website"
        type="url"
        placeholder="https://example.com"
        value={formState.websiteUrl}
        onChange={handleTextChange}
        slotProps={{ htmlInput: { maxLength: 200 } }}
      />
      <TextField
        disabled={isPending}
        id="linkedinUrl"
        name="linkedinUrl"
        label="LinkedIn"
        type="url"
        placeholder="https://www.linkedin.com/company/example"
        value={formState.linkedinUrl}
        onChange={handleTextChange}
        slotProps={{ htmlInput: { maxLength: 200 } }}
      />
    </FormDialog>
  );
};
