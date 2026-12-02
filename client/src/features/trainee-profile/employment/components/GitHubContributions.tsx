import { Alert, Box, CircularProgress, Link, Stack, Tooltip, Typography, useTheme } from '@mui/material';

import { GitHubContributionWeek } from '../api/types';
import { ProfileSection } from '../../../../components/profile/ProfileSection';
import dayjs from 'dayjs';
import { useGetGitHubContributions } from '../data/employment-queries';
import { useGetTrainee } from '../../data/trainee-queries';
import { useTraineeProfileContext } from '../../context/useTraineeProfileContext';

// The sizes of the calendar on github.com: a square, and a square with the gap after it.
const CELL_SIZE = 10;
const CELL_STEP = 13;
const WEEKDAY_LABEL_WIDTH = 30;
const MONTH_LABEL_HEIGHT = 16;
const GRAPH_HEIGHT = MONTH_LABEL_HEIGHT + 7 * CELL_STEP;
// The last year takes 53 columns.
const GRAPH_WIDTH = WEEKDAY_LABEL_WIDTH + 53 * CELL_STEP;

// GitHub's shades, from no contributions to the most.
const LIGHT_COLORS = ['#ebedf0', '#9be9a8', '#40c463', '#30a14e', '#216e39'];
// The first one is lighter than GitHub's, which cannot be seen on Dojo's dark background.
const DARK_COLORS = ['#333333', '#0e4429', '#006d32', '#26a641', '#39d353'];

// The month above the first week of each month. The first week gets one only when the next label is not right next to it.
const getMonthLabel = (weeks: GitHubContributionWeek[], index: number) => {
  const month = (week: number) => dayjs(weeks[week].firstDay).format('MMM');
  if (index === 0) {
    return weeks.length > 2 && month(2) === month(0) ? month(0) : null;
  }
  return month(index) !== month(index - 1) ? month(index) : null;
};

/**
 * The trainee's GitHub contribution calendar of the last year, drawn like the one on their GitHub profile.
 */
export const GitHubContributions = () => {
  const { traineeId } = useTraineeProfileContext();
  const githubHandle = useGetTrainee(traineeId).data?.contactInfo?.githubHandle;
  const { data: contributions, isPending, error } = useGetGitHubContributions(traineeId, githubHandle);
  const colors = useTheme().palette.mode === 'dark' ? DARK_COLORS : LIGHT_COLORS;

  return (
    <Box sx={{ width: GRAPH_WIDTH, maxWidth: '100%' }}>
      <ProfileSection
        title="GitHub activity"
        action={
          githubHandle && (
            <Link href={`https://github.com/${githubHandle}`} target="_blank" rel="noopener">
              @{githubHandle}
            </Link>
          )
        }
      >
        {!githubHandle ? (
          <Typography sx={{ color: 'text.secondary' }}>No GitHub handle yet. Add one on the Contact tab.</Typography>
        ) : error ? (
          <Alert severity="warning">{error.message}</Alert>
        ) : isPending ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', alignItems: 'center', height: GRAPH_HEIGHT }}>
            <CircularProgress />
          </Box>
        ) : (
          <Stack spacing={1}>
            <Typography variant="body2">
              {contributions.total.toLocaleString('en')} contribution{contributions.total === 1 ? '' : 's'} in the last
              year
            </Typography>

            <Box sx={{ overflowX: 'auto' }}>
              <Box
                component="svg"
                width={WEEKDAY_LABEL_WIDTH + contributions.weeks.length * CELL_STEP}
                height={GRAPH_HEIGHT}
                sx={{ display: 'block', color: 'text.secondary', fontSize: 12 }}
              >
                {['Mon', 'Wed', 'Fri'].map((weekday, index) => (
                  <text
                    key={weekday}
                    x={0}
                    y={MONTH_LABEL_HEIGHT + (index * 2 + 1) * CELL_STEP + 9}
                    fill="currentColor"
                  >
                    {weekday}
                  </text>
                ))}

                {contributions.weeks.map((week, weekIndex) => {
                  const x = WEEKDAY_LABEL_WIDTH + weekIndex * CELL_STEP;
                  return (
                    <g key={week.firstDay}>
                      <text x={x} y={10} fill="currentColor">
                        {getMonthLabel(contributions.weeks, weekIndex)}
                      </text>
                      {week.days.map((day) => (
                        <Tooltip
                          key={day.date}
                          title={`${day.count || 'No'} contribution${day.count === 1 ? '' : 's'} on ${dayjs(day.date).format('D MMMM')}`}
                          placement="top"
                          disableInteractive
                        >
                          <rect
                            x={x}
                            y={MONTH_LABEL_HEIGHT + dayjs(day.date).day() * CELL_STEP}
                            width={CELL_SIZE}
                            height={CELL_SIZE}
                            rx={2}
                            fill={colors[day.level]}
                          />
                        </Tooltip>
                      ))}
                    </g>
                  );
                })}
              </Box>
            </Box>

            <Stack
              direction="row"
              spacing={0.5}
              sx={{ alignItems: 'center', justifyContent: 'flex-end', color: 'text.secondary' }}
            >
              <Typography variant="caption">Less</Typography>
              {colors.map((color) => (
                <Box key={color} sx={{ width: CELL_SIZE, height: CELL_SIZE, borderRadius: '2px', bgcolor: color }} />
              ))}
              <Typography variant="caption">More</Typography>
            </Stack>
          </Stack>
        )}
      </ProfileSection>
    </Box>
  );
};
