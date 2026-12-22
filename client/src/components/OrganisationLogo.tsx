import { Avatar } from '@mui/material';
import BusinessIcon from '@mui/icons-material/Business';

interface OrganisationLogoProps {
  src: string | null;
  name: string;
  size: number;
}

/** The logo of an organisation, or a building when it has no logo or the logo does not load. */
export const OrganisationLogo = ({ src, name, size }: OrganisationLogoProps) => (
  // A span, so it can be part of a line of text.
  <Avatar component="span" variant="rounded" src={src ?? undefined} alt={name} sx={{ width: size, height: size }}>
    <BusinessIcon sx={{ width: '75%', height: '75%' }} />
  </Avatar>
);
