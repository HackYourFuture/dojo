import { Button, Menu, MenuItem } from '@mui/material';
import { MouseEvent, useState } from 'react';

import { ConfirmationDialog } from './ConfirmationDialog';
import DownloadIcon from '@mui/icons-material/Download';
import KeyboardArrowDownIcon from '@mui/icons-material/KeyboardArrowDown';
import { useMutation } from '@tanstack/react-query';

export interface CsvExport {
  label: string;
  // Downloads the CSV of what the list shows; when it rejects, the error's message is shown in the dialog.
  download: () => Promise<void>;
}

interface ExportCsvButtonProps {
  // With more than one, the button opens a menu to pick from.
  exports: CsvExport[];
}

/** Downloads the list as a CSV file with the filters of the page, once the user has confirmed the care it needs. */
export const ExportCsvButton = ({ exports }: ExportCsvButtonProps) => {
  const [menuAnchor, setMenuAnchor] = useState<HTMLElement | null>(null);
  // The export the dialog confirms, null while it is closed. An index, so Confirm runs it with the current filters.
  const [chosenIndex, setChosenIndex] = useState<number | null>(null);
  const hasMenu = exports.length > 1;
  const isMenuOpen = menuAnchor !== null;
  // A mutation, so a 401 ends the session like for any other request.
  const { mutate, isPending, error, reset } = useMutation({
    mutationFn: (index: number) => exports[index].download(),
    onSuccess: () => setChosenIndex(null),
  });

  // Closes the menu so it does not stay behind the dialog, and resets so an old failure does not show.
  const openDialog = (index: number) => {
    setMenuAnchor(null);
    reset();
    setChosenIndex(index);
  };

  const handleClick = (event: MouseEvent<HTMLElement>) => {
    if (hasMenu) {
      setMenuAnchor(event.currentTarget);
    } else {
      openDialog(0);
    }
  };

  const handleConfirm = () => {
    if (chosenIndex !== null) {
      mutate(chosenIndex);
    }
  };

  return (
    <>
      <Button
        variant="outlined"
        startIcon={<DownloadIcon />}
        endIcon={hasMenu ? <KeyboardArrowDownIcon /> : undefined}
        aria-haspopup={hasMenu ? 'menu' : undefined}
        aria-expanded={hasMenu ? isMenuOpen : undefined}
        onClick={handleClick}
      >
        Export CSV
      </Button>
      <Menu
        anchorEl={menuAnchor}
        open={isMenuOpen}
        onClose={() => setMenuAnchor(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
        transformOrigin={{ vertical: 'top', horizontal: 'right' }}
      >
        {exports.map((csvExport, index) => (
          <MenuItem key={csvExport.label} onClick={() => openDialog(index)}>
            {csvExport.label}
          </MenuItem>
        ))}
      </Menu>
      <ConfirmationDialog
        isOpen={chosenIndex !== null}
        title="Export personal information"
        icon={<DownloadIcon />}
        message="The CSV file contains personal information of the people in the list and must be handled with care: store it safely, share it only with those who need it, and delete it when you are done."
        confirmButtonText="Confirm and Download"
        isLoading={isPending}
        error={error?.message}
        onConfirm={handleConfirm}
        onCancel={() => setChosenIndex(null)}
      />
    </>
  );
};
