import { Autocomplete, Box, InputAdornment, SxProps, TextField, Theme } from '@mui/material';
import { MIN_ORGANISATION_QUERY_LENGTH, useSearchOrganisations } from '../data/organisation-queries';
import { OrganisationReference, OrganisationStatus } from '../Organisation';

import AddIcon from '@mui/icons-material/Add';
import { AddOrganisationDialog } from './AddOrganisationDialog';
import { OrganisationLogo } from '../../../components/OrganisationLogo';
import { organisationStatusLabels } from '../utils/organisationStatus';
import { useDebounce } from '../../../hooks/useDebounce';
import { useState } from 'react';

// An organisation to pick, with its status, so an inactive one stands out. Only search results have one.
type OrganisationOption = OrganisationReference & { status?: OrganisationStatus };

// The id of the last option, which opens the dialog to add the typed name as a new organisation.
const ADD_OPTION_ID = 'add';

interface OrganisationAutocompleteProps {
  label: string;
  value: OrganisationReference | null;
  onChange: (organisation: OrganisationReference | null) => void;
  error?: string;
  required?: boolean;
  disabled?: boolean;
  size?: 'small' | 'medium';
  // Shown while no organisation is picked.
  placeholder?: string;
  sx?: SxProps<Theme>;
}

/** Picks an organisation, searched on the API as the user types, or adds a new one in a dialog. */
export const OrganisationAutocomplete = ({
  label,
  value,
  onChange,
  error,
  required,
  disabled,
  size,
  placeholder,
  sx,
}: OrganisationAutocompleteProps) => {
  const [text, setText] = useState('');
  // The name the add dialog starts with, or null while it is closed.
  const [nameToAdd, setNameToAdd] = useState<string | null>(null);
  const query = useDebounce(text, 250);
  const { data: organisations = [], isFetching, isSuccess, isError } = useSearchOrganisations(query);
  const typedName = text.trim();
  const isTooShort = typedName.length < MIN_ORGANISATION_QUERY_LENGTH;
  // Once the search is done and none has this name.
  const canAdd =
    isSuccess &&
    !isFetching &&
    text === query &&
    !organisations.some((organisation) => organisation.name.toLowerCase() === typedName.toLowerCase());
  const options: OrganisationOption[] = canAdd
    ? [...organisations, { id: ADD_OPTION_ID, name: typedName, profilePath: '', thumbnailUrl: null }]
    : organisations;

  const handleChange = (organisation: OrganisationOption | null) => {
    if (organisation?.id === ADD_OPTION_ID) {
      setNameToAdd(organisation.name);
    } else {
      onChange(organisation);
    }
  };

  return (
    <>
      <Autocomplete<OrganisationOption>
        forcePopupIcon={false}
        size={size}
        options={options}
        value={value}
        disabled={disabled}
        inputValue={text}
        onInputChange={(_, newText) => setText(newText)}
        onChange={(_, organisation) => handleChange(organisation)}
        // Enter picks the highlighted option but never sends the form, which may still hold the one picked before.
        onKeyDown={(event) => {
          if (event.key === 'Enter') {
            event.preventDefault();
          }
        }}
        // The API already matched them, also on close spellings, which MUI's filter would drop.
        filterOptions={(options) => options}
        // Also until the typing pauses, so 'No organisations found' doesn't show before the search.
        loading={isFetching || (text !== query && !isTooShort)}
        // A failed search must not read as no match, or someone may add the organisation again.
        noOptionsText={
          isTooShort
            ? `Type at least ${MIN_ORGANISATION_QUERY_LENGTH} letters`
            : isError
              ? 'Could not search organisations'
              : 'No organisations found'
        }
        getOptionLabel={(organisation) => organisation.name}
        getOptionKey={(organisation) => organisation.id}
        isOptionEqualToValue={(option, organisation) => option.id === organisation.id}
        renderOption={({ key, ...optionProps }, organisation) => (
          <li key={key} {...optionProps}>
            <Box sx={{ display: 'flex', alignItems: 'center', gap: 1.5, width: '100%' }}>
              {organisation.id === ADD_OPTION_ID ? (
                <>
                  {/* As wide as a logo, so the text lines up with the names. */}
                  <AddIcon sx={{ width: 28 }} />
                  Add "{organisation.name}"
                </>
              ) : (
                <>
                  <OrganisationLogo src={organisation.thumbnailUrl} name={organisation.name} size={28} />
                  {organisation.name}
                </>
              )}
              <Box
                component="span"
                sx={{ marginLeft: 'auto', paddingLeft: 3, color: 'text.secondary', fontSize: '0.875rem' }}
              >
                {organisation.status && organisationStatusLabels[organisation.status]}
              </Box>
            </Box>
          </li>
        )}
        // Wider than the field when needed, so long names don't wrap.
        slotProps={{ popper: { placement: 'bottom-start', style: { minWidth: 'max-content' } } }}
        sx={sx}
        renderInput={(params) => (
          <TextField
            {...params}
            label={label}
            placeholder={placeholder}
            required={required}
            error={!!error}
            helperText={error}
            slotProps={{
              ...params.slotProps,
              // The picked organisation's logo before its name, but not before a search for another one.
              input: {
                ...params.slotProps.input,
                startAdornment: value && text === value.name && (
                  <InputAdornment position="start">
                    <OrganisationLogo src={value.thumbnailUrl} name={value.name} size={24} />
                  </InputAdornment>
                ),
              },
              // The API rejects a longer search.
              htmlInput: { ...params.slotProps.htmlInput, maxLength: 100 },
              inputLabel: { ...params.slotProps.inputLabel, shrink: true },
            }}
          />
        )}
      />
      {nameToAdd !== null && (
        <AddOrganisationDialog
          isOpen
          initialValues={{ name: nameToAdd, status: OrganisationStatus.NeverEngaged }}
          handleClose={() => setNameToAdd(null)}
          onCreated={onChange}
        />
      )}
    </>
  );
};
