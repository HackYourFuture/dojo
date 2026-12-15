package nl.hackyourfuture.dojoserver.partner.organisation.dto;

import nl.hackyourfuture.dojoserver.partner.contactperson.dto.ContactPersonResponse;
import nl.hackyourfuture.dojoserver.partner.organisation.Organisation;
import nl.hackyourfuture.dojoserver.shared.Csv;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** The contact persons export: one row per contact person, with the organisation's id and name in front. */
public final class OrganisationContactCsv {
    private OrganisationContactCsv() {
    }

    // A contact person with their organisation: one row of the file.
    private record Row(Organisation organisation, ContactPersonResponse contactPerson) {
    }

    public static String of(List<Organisation> organisations, Map<String, List<ContactPersonResponse>> contactPersons) {
        List<Csv.Column<Row>> columns = List.of(
                new Csv.Column<>("Organisation ID", row -> row.organisation().getId()),
                new Csv.Column<>("Organisation", row -> row.organisation().getName()),
                contactPerson("Name", ContactPersonResponse::name),
                contactPerson("Job title", ContactPersonResponse::jobTitle),
                contactPerson("Email", ContactPersonResponse::email),
                contactPerson("Phone", ContactPersonResponse::phone),
                contactPerson("LinkedIn URL", ContactPersonResponse::linkedinUrl),
                contactPerson("Notes", ContactPersonResponse::notes));

        List<Row> rows = organisations.stream()
                .flatMap(organisation -> contactPersons.getOrDefault(organisation.getId(), List.of()).stream()
                        .map(contactPerson -> new Row(organisation, contactPerson)))
                .toList();
        return Csv.of(columns, rows);
    }

    private static Csv.Column<Row> contactPerson(String header, Function<ContactPersonResponse, Object> field) {
        return new Csv.Column<>(header, row -> field.apply(row.contactPerson()));
    }
}
