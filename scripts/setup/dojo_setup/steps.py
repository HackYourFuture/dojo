"""The setup steps, in the order main.py runs them. Each step prints its own progress."""

from itertools import count

from rich.panel import Panel
from rich.progress import BarColumn, MofNCompleteColumn, Progress, SpinnerColumn, TextColumn, TimeRemainingColumn
from rich.prompt import Confirm, IntPrompt
from rich.table import Table

from dojo_setup import database, output
from dojo_setup.api import DojoApi
from dojo_setup.config import (
    DEFAULT_ORGANISATION_COUNT,
    DEFAULT_TRAINEE_COUNT,
    DEFAULT_VOLUNTEER_COUNT,
    ENV_FILE,
    SEED,
    TEST_USER_API_TOKEN,
    TEST_USER_EMAIL,
    Config,
    load_config,
)
from dojo_setup.data import CITIES, COUNTRIES
from dojo_setup.errors import SetupCancelled
from dojo_setup.generators import generate_organisation, generate_trainee, generate_volunteer
from dojo_setup.generators.randomness import fake
from dojo_setup.uploader import UploadReport, upload_organisation, upload_trainee, upload_volunteer

TOTAL_STEPS = 8
_step_numbers = count(1)


def _start_step(title: str) -> None:
    output.step(next(_step_numbers), TOTAL_STEPS, title)


def welcome() -> None:
    output.console.print(
        Panel.fit(
            "Fills your local Dojo database with dummy data for development and testing.\n"
            "Before you start, make sure PostgreSQL and the Dojo API server are running.",
            title="[bold]🛠️  Dojo Database Setup",
            border_style="cyan",
            padding=(1, 2),
        )
    )


def load_configuration() -> Config:
    _start_step("Configuration")
    config = load_config()
    output.success(f"Loaded settings from {ENV_FILE}")

    table = Table(show_header=False, box=None, padding=(0, 2))
    table.add_row("Database", f"postgresql://{config.db_host}:{config.db_port}/{config.db_name}")
    table.add_row("Database user", config.db_user)
    table.add_row("Dojo API", config.api_base_url)
    output.console.print(table)

    if not Confirm.ask("Are these settings correct?", default=True, console=output.console):
        raise SetupCancelled()
    return config


def prepare_database(config: Config) -> None:
    _start_step("Database")
    with database.connect(config) as connection:
        output.success(f"Connected to PostgreSQL as {config.db_user}")

        user_id, user_created = database.ensure_test_user(connection)
        if user_created:
            output.success(f"Created the test user {TEST_USER_EMAIL}")
        else:
            output.skipped(f"Test user {TEST_USER_EMAIL} already exists")

        token_created = database.ensure_api_token(connection, user_id)
        if token_created:
            output.success("Created the test user's API token")
        else:
            output.skipped("Test user's API token already exists")

        # Replaced on every run, so the tables always match the JSON files
        database.replace_countries(connection, COUNTRIES)
        database.replace_cities(connection, CITIES)
        output.success(f"Loaded {len(COUNTRIES)} countries and {len(CITIES)} cities")

        existing_trainees = database.count_trainees(connection)
        existing_volunteers = database.count_volunteers(connection)
        existing_organisations = database.count_organisations(connection)

    if existing_trainees or existing_volunteers or existing_organisations:
        output.warning(
            f"The database already contains {existing_trainees} trainees, {existing_volunteers} volunteers "
            f"and {existing_organisations} organisations. Every run generates the same data, so trainees and "
            "volunteers from an earlier run will be rejected as duplicates and organisations will be added again."
        )
        if not Confirm.ask("Continue anyway?", default=False, console=output.console):
            raise SetupCancelled()


def connect_to_api(config: Config) -> DojoApi:
    _start_step("Dojo API")
    api = DojoApi(config.api_base_url, TEST_USER_API_TOKEN)
    api.check_connection()
    output.success(f"Connected to {config.api_base_url} as the test user")
    return api


def choose_amounts() -> tuple[int, int, int]:
    """Asks how many trainees, volunteers and organisations to generate."""
    _start_step("Options")
    output.info(f"Data is generated from seed {SEED}, so every run produces the same data.")
    trainee_count = _ask_count("How many trainees should be generated?", DEFAULT_TRAINEE_COUNT)
    volunteer_count = _ask_count("How many volunteers should be generated?", DEFAULT_VOLUNTEER_COUNT)
    organisation_count = _ask_count("How many organisations should be generated?", DEFAULT_ORGANISATION_COUNT)

    question = (
        f"Generate {trainee_count} trainees, {volunteer_count} volunteers and {organisation_count} organisations now?"
    )
    if not Confirm.ask(question, default=True, console=output.console):
        raise SetupCancelled()
    return trainee_count, volunteer_count, organisation_count


def generate_organisations(api: DojoApi, organisation_count: int, report: UploadReport) -> list[str]:
    """Returns the ids of the organisations the API accepted, for the trainees and volunteers to work at."""
    _start_step("Organisations")
    organisation_ids: list[str] = []
    if organisation_count == 0:
        output.skipped("No organisations requested")
        return organisation_ids
    # The script only creates the test user, so any other user in the database can be a responsible too.
    staff_ids = [user["id"] for user in api.get_users() if user["isActive"]]
    with _progress_bar("Generating organisations") as progress:
        for _ in progress.track(range(organisation_count)):
            errors_before = len(report.errors)
            organisation_id = upload_organisation(api, generate_organisation(staff_ids), report)
            if organisation_id is not None:
                organisation_ids.append(organisation_id)
            _show_new_errors(report, errors_before)
    output.success(f"Created {report.organisations} of {organisation_count} organisations")
    return organisation_ids


def generate_trainees(
    api: DojoApi, trainee_count: int, report: UploadReport, organisation_ids: list[str]
) -> list[str]:
    """Returns the ids of the trainees the API accepted, for the volunteers to mentor."""
    _start_step("Trainees")
    trainee_ids: list[str] = []
    if trainee_count == 0:
        output.skipped("No trainees requested")
        return trainee_ids
    with _progress_bar("Generating trainees") as progress:
        for index in progress.track(range(trainee_count)):
            # Seeded one by one, so the trainees stay the same whatever the organisations are.
            fake.seed_instance(f"{SEED}-trainee-{index}")
            errors_before = len(report.errors)
            trainee_id = upload_trainee(api, generate_trainee(organisation_ids), report)
            if trainee_id is not None:
                trainee_ids.append(trainee_id)
            _show_new_errors(report, errors_before)
    output.success(f"Created {report.trainees} of {trainee_count} trainees")
    return trainee_ids


def generate_volunteers(
    api: DojoApi,
    volunteer_count: int,
    report: UploadReport,
    trainee_ids: list[str],
    organisation_ids: list[str],
) -> None:
    _start_step("Volunteers")
    if volunteer_count == 0:
        output.skipped("No volunteers requested")
        return
    with _progress_bar("Generating volunteers") as progress:
        for index in progress.track(range(volunteer_count)):
            # Seeded one by one, so the volunteers stay the same whatever the trainees and organisations are.
            fake.seed_instance(f"{SEED}-volunteer-{index}")
            errors_before = len(report.errors)
            upload_volunteer(api, generate_volunteer(trainee_ids, organisation_ids), report)
            _show_new_errors(report, errors_before)
    output.success(f"Created {report.volunteers} of {volunteer_count} volunteers")


def show_summary(report: UploadReport) -> None:
    _start_step("Summary")
    table = Table(show_header=False, box=None, padding=(0, 2))
    table.add_row("Trainees", str(report.trainees))
    table.add_row("Trainee pictures", str(report.trainee_pictures))
    table.add_row("Assessments", str(report.assessments))
    table.add_row("Trainee interactions", str(report.trainee_interactions))
    table.add_row("Employment records", str(report.employment_history))
    table.add_row("Volunteers", str(report.volunteers))
    table.add_row("Volunteer pictures", str(report.volunteer_pictures))
    table.add_row("Volunteer interactions", str(report.volunteer_interactions))
    table.add_row("Volunteer assignments", str(report.volunteer_assignments))
    table.add_row("Mentorships", str(report.mentorships))
    table.add_row("Check-ins", str(report.checkins))
    table.add_row("Organisations", str(report.organisations))
    table.add_row("Logos", str(report.logos))
    table.add_row("Contact persons", str(report.contact_persons))
    table.add_row("Organisation interactions", str(report.organisation_interactions))
    output.console.print(table)

    if report.errors:
        output.warning(f"{len(report.errors)} requests were rejected, see the warnings above.")
    output.success(
        f"[bold]Done. You are ready to go![/] Use the API token [bold]{TEST_USER_API_TOKEN}[/] to call the API."
    )


def _ask_count(question: str, default: int) -> int:
    while True:
        answer = IntPrompt.ask(question, default=default, console=output.console)
        if answer >= 0:
            return answer
        output.warning("Please enter 0 or a positive number.")


def _progress_bar(label: str) -> Progress:
    return Progress(
        SpinnerColumn(),
        TextColumn(label),
        BarColumn(),
        MofNCompleteColumn(),
        TextColumn("·"),
        TimeRemainingColumn(),
        console=output.console,
    )


def _show_new_errors(report: UploadReport, errors_before: int) -> None:
    for error in report.errors[errors_before:]:
        output.warning(error)
