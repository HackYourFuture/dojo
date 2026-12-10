import {
  Autocomplete,
  Checkbox,
  FormControlLabel,
  SelectChangeEvent,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { ChangeEvent, useState } from 'react';
import { Gender, genderOptions } from '../../../data/types/Person';
import { VolunteerAssignmentType, volunteerAssignmentTypeLabels } from '../VolunteerAssignmentType';
import { VolunteerExpertise, volunteerExpertiseLabels } from '../VolunteerExpertise';
import { VolunteerType, volunteerTypeLabels } from '../VolunteerType';
import { emailValidationError, nameValidationError } from '../../../data/text';

import { DropdownSelect } from '../../../components/DropdownSelect';
import { FormDialog } from '../../../components/FormDialog';
import { NewVolunteer } from '../Volunteer';
import { useCreateVolunteer } from '../data/mutations';
import { useNavigate } from 'react-router';

interface AddVolunteerDialogProps {
  isOpen: boolean;
  handleClose: () => void;
}

type FormErrors = Partial<Record<'firstName' | 'lastName' | 'email', string>>;

const INITIAL_STATE: NewVolunteer = {
  firstName: '',
  lastName: '',
  gender: null,
  isRemote: false,
  email: '',
  phone: '',
  volunteerTypes: [],
  expertise: [],
  rolePreferences: [],
};

// The errors of the fields that fail, or null when the form can be sent.
const getFormErrors = (formState: NewVolunteer): FormErrors | null => {
  const errors: FormErrors = {};
  const firstNameError = nameValidationError(formState.firstName);
  if (firstNameError) {
    errors.firstName = firstNameError;
  }
  const lastNameError = nameValidationError(formState.lastName);
  if (lastNameError) {
    errors.lastName = lastNameError;
  }
  const emailError = emailValidationError(formState.email);
  if (emailError) {
    errors.email = emailError;
  }
  return Object.keys(errors).length > 0 ? errors : null;
};

/** The dialog to add a volunteer, which opens the profile of the new volunteer. */
export const AddVolunteerDialog = ({ isOpen, handleClose }: AddVolunteerDialogProps) => {
  const navigate = useNavigate();
  const { mutate: createVolunteer, isPending, error: submitError, reset } = useCreateVolunteer();

  const [formState, setFormState] = useState<NewVolunteer>(INITIAL_STATE);
  const [errors, setErrors] = useState<FormErrors>({});

  // Also forgets the error of the last attempt, so it is not shown the next time the dialog opens.
  const onClose = () => {
    setFormState(INITIAL_STATE);
    setErrors({});
    reset();
    handleClose();
  };

  const handleTextChange = (event: ChangeEvent<HTMLInputElement>) => {
    const { name, value } = event.target;
    setErrors((prevErrors) => ({ ...prevErrors, [name]: undefined }));
    setFormState((prevState) => ({ ...prevState, [name]: value }));
  };

  const handleGenderChange = (event: SelectChangeEvent<string>) => {
    // The empty option clears the gender.
    const gender = event.target.value ? (event.target.value as Gender) : null;
    setFormState((prevState) => ({ ...prevState, gender }));
  };

  const handleSubmit = () => {
    const formErrors = getFormErrors(formState);
    if (formErrors) {
      setErrors(formErrors);
      return;
    }

    createVolunteer(formState, {
      onSuccess: (volunteer) => {
        onClose();
        navigate(volunteer.profilePath);
      },
    });
  };

  return (
    <FormDialog
      isOpen={isOpen}
      title="New volunteer"
      submitLabel="Create"
      isSaving={isPending}
      error={submitError && `An error occurred while creating the volunteer: ${submitError.message || 'unknown'}`}
      onClose={onClose}
      onSubmit={handleSubmit}
    >
      {/* Aligned to the top, so one name's error message does not stretch the other. */}
      <Stack direction="row" spacing={2} sx={{ alignItems: 'flex-start' }}>
        <TextField
          required
          disabled={isPending}
          id="firstName"
          name="firstName"
          label="First name"
          value={formState.firstName}
          onChange={handleTextChange}
          error={!!errors.firstName}
          helperText={errors.firstName}
          slotProps={{ htmlInput: { maxLength: 100 } }}
          sx={{ flex: 1 }}
        />
        <TextField
          required
          disabled={isPending}
          id="lastName"
          name="lastName"
          label="Last name"
          value={formState.lastName}
          onChange={handleTextChange}
          error={!!errors.lastName}
          helperText={errors.lastName}
          slotProps={{ htmlInput: { maxLength: 100 } }}
          sx={{ flex: 1 }}
        />
      </Stack>
      {/* Aligned to the top, so the email's error message does not stretch the gender. */}
      <Stack direction="row" spacing={2} sx={{ alignItems: 'flex-start' }}>
        <DropdownSelect
          id="gender"
          name="gender"
          label="Gender"
          options={genderOptions}
          nullable
          disabled={isPending}
          value={formState.gender ?? undefined}
          onChange={handleGenderChange}
        />
        <TextField
          required
          disabled={isPending}
          id="email"
          name="email"
          label="Email"
          type="email"
          placeholder="jane.roe@example.com"
          value={formState.email}
          onChange={handleTextChange}
          error={!!errors.email}
          helperText={errors.email}
          slotProps={{ htmlInput: { maxLength: 100 } }}
          sx={{ flex: 1 }}
        />
      </Stack>
      <Stack direction="row" spacing={2} sx={{ alignItems: 'center' }}>
        <TextField
          disabled={isPending}
          id="phone"
          name="phone"
          label="Phone"
          type="tel"
          placeholder="+31612345678"
          value={formState.phone}
          onChange={handleTextChange}
          slotProps={{ htmlInput: { maxLength: 30 } }}
          // As wide as the gender dropdown above it.
          sx={{ width: '25ch' }}
        />
        <FormControlLabel
          label={
            <>
              Remote{' '}
              <Typography component="span" variant="caption" sx={{ color: 'text.secondary' }}>
                (outside NL)
              </Typography>
            </>
          }
          disabled={isPending}
          control={
            <Checkbox
              id="isRemote"
              checked={formState.isRemote}
              onChange={(event) => setFormState((prevState) => ({ ...prevState, isRemote: event.target.checked }))}
            />
          }
        />
      </Stack>
      <Autocomplete
        multiple
        filterSelectedOptions
        disableCloseOnSelect
        id="volunteerTypes"
        options={Object.values(VolunteerType)}
        value={formState.volunteerTypes}
        getOptionLabel={(type) => volunteerTypeLabels[type]}
        disabled={isPending}
        onChange={(_, volunteerTypes) => setFormState((prevState) => ({ ...prevState, volunteerTypes }))}
        renderInput={(params) => <TextField {...params} label="Volunteer types" />}
      />
      <Autocomplete
        multiple
        filterSelectedOptions
        disableCloseOnSelect
        id="expertise"
        options={Object.values(VolunteerExpertise)}
        value={formState.expertise}
        getOptionLabel={(expertise) => volunteerExpertiseLabels[expertise]}
        disabled={isPending}
        onChange={(_, expertise) => setFormState((prevState) => ({ ...prevState, expertise }))}
        renderInput={(params) => <TextField {...params} label="Expertise" />}
      />
      <Autocomplete
        multiple
        filterSelectedOptions
        disableCloseOnSelect
        id="rolePreferences"
        options={Object.values(VolunteerAssignmentType)}
        value={formState.rolePreferences}
        getOptionLabel={(assignmentType) => volunteerAssignmentTypeLabels[assignmentType]}
        disabled={isPending}
        onChange={(_, rolePreferences) => setFormState((prevState) => ({ ...prevState, rolePreferences }))}
        renderInput={(params) => <TextField {...params} label="Role preferences" />}
      />
    </FormDialog>
  );
};
