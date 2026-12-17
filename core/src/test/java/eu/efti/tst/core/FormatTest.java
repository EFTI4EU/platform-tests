package eu.efti.tst.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static eu.efti.tst.core.Fixtures.DATASET;
import static eu.efti.tst.core.Fixtures.DATASET_ID;
import static eu.efti.tst.core.Fixtures.FORMAT;
import static eu.efti.tst.core.Fixtures.GATE;
import static eu.efti.tst.core.Fixtures.PLATFORM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class FormatTest {

    private static final Path XM_DIR = Path.of("..", "formats", "xm-v1.0-beta");
    private static final Format XM = Format.load(XM_DIR);

    private static final Map<String, String> ALL_VALUES = Map.ofEntries(
            Map.entry("requestId", "req-1"), Map.entry("referencedRequestId", "req-0"), Map.entry("gateId", GATE),
            Map.entry("platformId", PLATFORM), Map.entry("datasetId", DATASET_ID), Map.entry("subsetIds", "S1 S2"),
            Map.entry("message", "Please check"), Map.entry("status", "404"), Map.entry("description", "Not found"),
            Map.entry("dataset", DATASET), Map.entry("identifiers", FORMAT.deriveIdentifiers(DATASET)));

    private static ParsedMessage parse(String xml) {
        return FORMAT.parse(Fixtures.toPlatform(xml, Instant.now()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"<dataRequest", "", "<dataRequest/>", "<x:dataRequest xmlns:x='urn:other'/>"})
    void kindIsUnknownForMalformedOrForeignXml(String xml) {
        assertThat(parse(xml).kind()).isEqualTo(MessageKind.UNKNOWN);
    }

    @Test
    void parseReadsTheFieldsOfADataRequest() {
        ParsedMessage message = parse(Fixtures.dataRequest("req-1", "S1 S2"));

        assertThat(message.kind()).isEqualTo(MessageKind.DATA_REQUEST);
        assertThat(message.malformation()).isEmpty();
        assertThat(message.requestId()).contains("req-1");
        assertThat(message.gateId()).contains(GATE);
        assertThat(message.platformId()).contains(PLATFORM);
        assertThat(message.datasetId()).contains(DATASET_ID);
        assertThat(message.subsetIds()).containsExactly("S1", "S2");
        assertThat(message.status()).isEmpty();
        assertThat(message.success()).isFalse();
        assertThat(message.dataset()).isEmpty();
    }

    @Test
    void parseReadsTheReferencedRequestOfAFollowUp() {
        ParsedMessage message = parse(Fixtures.followUp("fu-1", "req-1"));

        assertThat(message.kind()).isEqualTo(MessageKind.FOLLOW_UP);
        assertThat(message.requestId()).contains("fu-1");
        assertThat(message.referencedRequestId()).contains("req-1");
        assertThat(message.message()).contains("Please check the plate");
    }

    @Test
    void parseReadsStatusDescriptionAndDataSetOfResponses() {
        ParsedMessage success = parse(Fixtures.dataResponse("req-1", DATASET));
        ParsedMessage error = parse(Fixtures.errorResponse("data-response-error", "req-2"));

        assertThat(success.status()).contains("200");
        assertThat(success.success()).isTrue();
        assertThat(success.description()).isEmpty();
        assertThat(success.dataset()).hasValueSatisfying(dataset -> assertThat(dataset).contains("AB123"));
        assertThat(error.status()).contains("404");
        assertThat(error.success()).isFalse();
        assertThat(error.description()).contains("Unknown data set");
        assertThat(error.dataset()).isEmpty();
    }

    @Test
    void parseReadsDataSetIdAndIdentifiersOfAnUpload() {
        ParsedMessage message = parse(Fixtures.identifierUpload(DATASET_ID, DATASET));

        assertThat(message.kind()).isEqualTo(MessageKind.IDENTIFIER_UPLOAD);
        assertThat(message.datasetId()).contains(DATASET_ID);
        assertThat(message.identifiers()).hasValueSatisfying(xml -> assertThat(xml).contains("AB123"));
    }

    @Test
    void parseNeverThrowsOnMalformedPayloads() {
        ParsedMessage message = parse("<dataResponse status='200'>");

        assertThat(message.kind()).isEqualTo(MessageKind.UNKNOWN);
        assertThat(message.malformation()).hasValueSatisfying(error -> assertThat(error).startsWith("Not well-formed XML"));
        assertThat(message.requestId()).isEmpty();
    }

    @Test
    void parseRejectsDoctypeDeclarations() {
        String xxe = "<?xml version='1.0'?><!DOCTYPE x [<!ENTITY e SYSTEM 'file:///etc/passwd'>]>"
                + "<dataResponse xmlns='urn:tst:mini:messages' status='200' requestId='&e;'/>";

        assertThat(parse(xxe).malformation()).isPresent();
        assertThat(FORMAT.validateSchema(xxe)).isNotEmpty();
    }

    @Test
    void renderEscapesTextValuesAndRepeatsSections() {
        Map<String, String> values = new HashMap<>(ALL_VALUES);
        values.put("message", "a < b & \"c\"");
        values.put("subsetIds", " S1\nS2  ");

        String followUp = FORMAT.render("follow-up", values);
        String request = FORMAT.render("data-request", values);

        assertThat(parse(followUp).message()).contains("a < b & \"c\"");
        assertThat(parse(request).subsetIds()).containsExactly("S1", "S2");
        assertThat(FORMAT.validateSchema(followUp)).isEmpty();
    }

    @Test
    void renderInsertsRawFragmentsWithoutXmlDeclaration() {
        assertThat(DATASET).startsWith("<?xml");

        String response = Fixtures.dataResponse("req-1", DATASET);

        assertThat(response).containsOnlyOnce("<?xml");
        assertThat(FORMAT.validateSchema(response)).isEmpty();
    }

    @Test
    void renderFailsForMissingValuesAndUnknownTemplates() {
        assertThatThrownBy(() -> FORMAT.render("data-request", Map.of("requestId", "1")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("gateId");
        assertThatThrownBy(() -> FORMAT.render("no-such-template", ALL_VALUES))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> FORMAT.render("../format", ALL_VALUES))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Invalid template name");
    }

    @Test
    void hasTemplateTellsWhetherTheFormatProvidesAnOptionalTemplate() {
        assertThat(FORMAT.hasTemplate("follow-up")).isTrue();
        assertThat(FORMAT.hasTemplate("follow-up-with-attachment")).isFalse();
        assertThat(XM.hasTemplate("follow-up-with-attachment")).isTrue();
        assertThat(FORMAT.hasTemplate("../format")).isFalse();
    }

    @Test
    void validateSchemaReportsAllErrorsWithPosition() {
        String xml = """
                <dataResponse xmlns="urn:tst:mini:messages" status="9999">
                  <unexpected/>
                </dataResponse>""";

        assertThat(FORMAT.validateSchema(xml))
                .hasSizeGreaterThanOrEqualTo(2)
                .allSatisfy(error -> assertThat(error).matches("\\d+:\\d+: .*"));
    }

    @Test
    void validateSchemaReportsMalformedXml() {
        assertThat(FORMAT.validateSchema("<dataResponse")).singleElement();
    }

    @Test
    void followUpAcknowledgementsMayEchoTheFollowUpOrTheReferencedRequest() {
        ParsedMessage followUp = parse(Fixtures.followUp("fu-1", "req-1"));
        ParsedMessage withoutRequestId = parse(FORMAT.render("follow-up-missing-request-id", ALL_VALUES));
        ParsedMessage request = parse(Fixtures.dataRequest("req-1", "S1"));

        assertThat(FORMAT.correlationKey(followUp)).isEqualTo(Optional.of("fu-1"));
        assertThat(FORMAT.acceptedEchoes(followUp)).containsExactly("fu-1", "req-1");
        assertThat(FORMAT.correlationKey(withoutRequestId)).isEmpty();
        assertThat(FORMAT.acceptedEchoes(withoutRequestId)).isEmpty();
        assertThat(FORMAT.acceptedEchoes(request)).containsExactly("req-1");
    }

    @Test
    void testDataSetsAreFilesOfTheFormat() {
        assertThat(FORMAT.testData("shipment")).isEqualTo(DATASET);
        assertThatThrownBy(() -> FORMAT.testData("other")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no test data set other");
        assertThatThrownBy(() -> FORMAT.testData("../shipment")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void descriptorValuesAreExposed() {
        assertThat(FORMAT.version()).isEqualTo("mini");
        assertThat(FORMAT.maxFollowUpTextLength()).isEqualTo(100);
        assertThat(FORMAT.invalidRequestStatus()).isEqualTo("400");
        assertThat(FORMAT.notFoundStatus()).isEqualTo("404");
    }

    @Test
    void successStatusOfTheDescriptorReachesTheSchematron(@TempDir Path dir) {
        Format format = Format.load(Fixtures.formatCopy(dir, "format.properties",
                properties -> properties.replace("status.success=200", "status.success=201")));
        String successWith201 = Fixtures.dataResponse("req-1", DATASET).replace("status=\"200\"", "status=\"201\"");

        assertThat(format.validateRules(successWith201)).isEmpty();
        assertThat(format.validateRules(Fixtures.dataResponse("req-1", DATASET))).extracting(RuleViolation::message)
                .contains("A data response with status '200' does not carry an error description.");
    }

    @Test
    void blankAnnotationFileMeansTheAnnotationsAreInTheXsd(@TempDir Path dir) {
        Format format = Format.load(Fixtures.formatCopy(dir, "format.properties", properties -> properties + "\nannotation.file=\n"));

        assertThat(format.subsets()).isEqualTo(FORMAT.subsets());
    }

    @Test
    void loadFailsForSubsetStatusCodesWithoutDeclaredMeaning(@TempDir Path dir) {
        Path format = Fixtures.formatCopy(dir, "format.properties", properties -> properties.replace(" C/M", ""));

        assertThatThrownBy(() -> Format.load(format)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'C/M'");
    }

    @Test
    void loadFailsWithIllegalArgumentForABrokenSchematron(@TempDir Path dir) {
        Path format = Fixtures.formatCopy(dir, "schematron/messages.sch", schematron -> schematron.replace("</sch:schema>", ""));

        assertThatThrownBy(() -> Format.load(format)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Schematron");
    }

    @Test
    void loadFailsForSchematronRolesThatAreNoTestCase(@TempDir Path dir) {
        Path format = Fixtures.formatCopy(dir, "schematron/messages.sch",
                schematron -> schematron.replace("role=\"T-DAT-03\"", "role=\"T-DAT-99\""));

        assertThatThrownBy(() -> Format.load(format)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("[T-DAT-99]");
    }

    @Test
    void limitationsAreStatedPerTestCase(@TempDir Path dir) {
        Format format = Format.load(Fixtures.formatCopy(dir, "format.properties",
                properties -> properties + "\nlimitation.T-DAT-02=no timestamp\n"));

        assertThat(format.limitation("T-DAT-02")).contains("no timestamp");
        assertThat(format.limitation("T-DAT-03")).isEmpty();
    }

    @Test
    void loadFailsForLimitationsOfUnknownTestCases(@TempDir Path dir) {
        Path format = Fixtures.formatCopy(dir, "format.properties", properties -> properties + "\nlimitation.T-DAT-99=x\n");

        assertThatThrownBy(() -> Format.load(format)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("[T-DAT-99]");
    }

    @Test
    void loadFailsForUnsupportedConstructsInTheDataSetSchema(@TempDir Path dir) {
        Path format = Fixtures.formatCopy(dir, "xsd/dataset.xsd", xsd -> xsd.replace(
                "<xsd:element name=\"hazard\" type=\"xsd:token\" minOccurs=\"0\">",
                "<xsd:any namespace=\"##other\" processContents=\"skip\" minOccurs=\"0\"/>"
                        + "<xsd:element name=\"hazard\" type=\"xsd:token\" minOccurs=\"0\">"));

        assertThatThrownBy(() -> Format.load(format)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("dataset.xsd").hasMessageContaining("xsd:any in type Shipment is not supported");
    }

    @Test
    void validateSchemaUsesTheSchemaOfTheMessageKind(@TempDir Path dir) {
        Format format = Format.load(Fixtures.formatCopy(dir, "format.properties", properties -> properties.replace(
                "validation.xsd.FOLLOW_UP_ACK=xsd/messages.xsd", "validation.xsd.FOLLOW_UP_ACK=xsd/dataset.xsd")));

        assertThat(format.validateSchema(Fixtures.followUpAck("req-1"))).isNotEmpty();
        assertThat(format.validateSchema(Fixtures.dataResponse("req-1", DATASET))).isEmpty();
        assertThat(format.validateSchema("<x:dataRequest xmlns:x='urn:other'/>")).singleElement().asString()
                .contains("Not a message of format mini");
    }

    @Test
    void renderGeneratesMessageIdAndTimestampUnlessGiven(@TempDir Path dir) throws IOException {
        Path copy = Fixtures.formatCopy(dir, "templates/follow-up-ack-success.xml",
                template -> template.replace("requestId=", "messageId=\"{{messageId}}\" again=\"{{messageId}}\" at=\"{{timestamp}}\" requestId="));
        Format withoutPattern = Format.load(copy);
        Files.writeString(copy.resolve("format.properties"), "\ntimestamp.pattern=yyyyMMddHHmmssZ\n", StandardOpenOption.APPEND);
        Format format = Format.load(copy);
        Pattern attributes = Pattern.compile("messageId=\"([^\"]+)\" again=\"([^\"]+)\" at=\"([^\"]+)\"");

        Matcher first = attributes.matcher(format.render("follow-up-ack-success", Map.of("requestId", "req-1")));
        Matcher second = attributes.matcher(format.render("follow-up-ack-success", Map.of("requestId", "req-1")));
        String given = format.render("follow-up-ack-success", Map.of("requestId", "req-1", "messageId", "m-1", "timestamp", "t-1"));

        assertThat(first.find() && second.find()).isTrue();
        assertThat(UUID.fromString(first.group(1))).isNotEqualTo(UUID.fromString(second.group(1)));
        assertThat(first.group(2)).isEqualTo(first.group(1));
        assertThat(ZonedDateTime.parse(first.group(3), DateTimeFormatter.ofPattern("yyyyMMddHHmmssZ")))
                .isCloseTo(ZonedDateTime.now(), within(1, ChronoUnit.MINUTES));
        assertThat(given).contains("messageId=\"m-1\"", "at=\"t-1\"");
        assertThatThrownBy(() -> withoutPattern.render("follow-up-ack-success", Map.of("requestId", "req-1")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("needs a value for timestamp");
    }

    @Test
    void renderTruncatesTheDescriptionToTheMaximumLengthOfTheFormat(@TempDir Path dir) {
        Format format = Format.load(Fixtures.formatCopy(dir, "format.properties", properties -> properties + "\ndescription.maxLength=3\n"));
        Map<String, String> values = new HashMap<>(Map.of("requestId", "req-1", "status", "404"));

        values.put("description", "ab\uD83D\uDE00cd");
        assertThat(parse(format.render("data-response-error", values)).description()).contains("ab\uD83D\uDE00");
        values.put("description", "abc");
        assertThat(parse(format.render("data-response-error", values)).description()).contains("abc");
        assertThat(parse(FORMAT.render("data-response-error", Map.of("requestId", "req-1", "status", "404",
                "description", "Unknown data set"))).description()).contains("Unknown data set");
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            // the equipment ID is mandatory in S2, its registration country optional
            "EQ1|PL|TE|1; S2; true",
            "|PL||; S2; false",
            // values with one field per value
            "EQ1|||; S2; true",
            // the sequence number belongs to S3, but the equipment holding it does not
            "|||1; S3; false",
            "EQ1|PL|TE|1; S1; false"})
    void identifierMustBeReturnedIfAFieldOfItsValuesIsRequiredInTheSubsets(String value, String subset, boolean required) {
        assertThat(FORMAT.mustBeReturned(IdentifierType.TRANSPORT_EQUIPMENT, List.of(value), Set.of(subset))).isEqualTo(required);
    }

    @Test
    void identifierWithoutDataSetElementNeedNotBeReturned(@TempDir Path dir) {
        Format format = Format.load(Fixtures.formatCopy(dir, "format.properties", properties -> properties.replace(
                "identifier.TRANSPORT_EQUIPMENT.dataset=equipment/id,", "identifier.TRANSPORT_EQUIPMENT.dataset=,")));

        assertThat(FORMAT.mustBeReturned(IdentifierType.TRANSPORT_EQUIPMENT, List.of("EQ1|||"), Set.of("S2"))).isTrue();
        assertThat(format.mustBeReturned(IdentifierType.TRANSPORT_EQUIPMENT, List.of("EQ1|||"), Set.of("S2"))).isFalse();
        assertThat(format.mustBeReturned(IdentifierType.TRANSPORT_EQUIPMENT, List.of("||TE|"), Set.of("S2"))).isTrue();
        assertThat(FORMAT.mustBeReturned(IdentifierType.TRANSPORT_EQUIPMENT, List.of(), Set.of("S2"))).isFalse();
    }

    @Test
    void identifiersOfFormatXmThatAnUploadMayOmitAreReadFromDataSetAndUpload() {
        String country = "<ram:OccurrenceLogisticsLocation><ram:PostalTradeAddress><ram:CountryID>%s</ram:CountryID>"
                + "</ram:PostalTradeAddress></ram:OccurrenceLogisticsLocation>";
        String date = "<ram:ActualOccurrenceDateTime><udt:DateTimeString format='%s'>%s</udt:DateTimeString></ram:ActualOccurrenceDateTime>";
        String dataset = "<SpecifiedSupplyChainConsignment xmlns='urn:eu:move:eFTI:data:standard:FTI010GetCmdsResponse:1' "
                + "xmlns:ram='urn:eu:move:eFTI:data:standard:ReusableAggregateBusinessInformationEntity:34' "
                + "xmlns:udt='urn:eu:move:eFTI:data:standard:UnqualifiedDataType:34'>"
                + "<ram:CarrierAcceptanceLogisticsLocation><ram:PostalTradeAddress><ram:CountryID>DE</ram:CountryID>"
                + "</ram:PostalTradeAddress></ram:CarrierAcceptanceLogisticsLocation>"
                + "<ram:ConsigneeReceiptLogisticsLocation><ram:PostalTradeAddress><ram:CountryID>IT</ram:CountryID>"
                + "</ram:PostalTradeAddress></ram:ConsigneeReceiptLogisticsLocation>"
                + "<ram:UtilizedLogisticsTransportEquipment><ram:CarriedAssociatedTransportEquipment><ram:CategoryCode>SW"
                + "</ram:CategoryCode></ram:CarriedAssociatedTransportEquipment></ram:UtilizedLogisticsTransportEquipment>"
                + "<ram:MainCarriageLogisticsTransportMovement><ram:ModeCode>3</ram:ModeCode>"
                + "<ram:LoadingTransportEvent>" + date.formatted("205", "202609150800+0200") + country.formatted("AT")
                + "</ram:LoadingTransportEvent>"
                + "<ram:UnloadingTransportEvent>" + date.formatted("102", "20260916") + country.formatted("CH")
                + "</ram:UnloadingTransportEvent>"
                + "<ram:UsedLogisticsTransportMeans><ram:TypeCode>1501</ram:TypeCode></ram:UsedLogisticsTransportMeans>"
                + "</ram:MainCarriageLogisticsTransportMovement></SpecifiedSupplyChainConsignment>";
        String upload = XM.render("identifier-upload", Map.of("requestId", UUID.randomUUID().toString(), "datasetId", DATASET_ID,
                "gateId", GATE, "platformId", PLATFORM, "identifiers", XM.deriveIdentifiers(dataset)));
        IdentifierSet uploaded = XM.identifiers(XM.parse(Fixtures.toPlatform(upload, Instant.now())).identifiers().orElseThrow());

        assertThat(XM.validateSchema(upload)).isEmpty();
        assertThat(Arrays.stream(IdentifierType.values()).filter(type -> !type.required()))
                .allSatisfy(type -> assertThat(uploaded.get(type)).as(type.toString()).isEqualTo(XM.identifiers(dataset).get(type)));
        assertThat(uploaded.values()).containsAllEntriesOf(Map.of(
                IdentifierType.TRANSPORT_MEANS_TYPE, List.of("1501"), IdentifierType.CARRIED_EQUIPMENT_CATEGORY, List.of("SW"),
                IdentifierType.CARRIER_ACCEPTANCE_COUNTRY, List.of("DE"), IdentifierType.DELIVERY_COUNTRY, List.of("IT"),
                IdentifierType.LOADING_DATE, List.of("2026-09-15T06:00:00Z|205"), IdentifierType.LOADING_COUNTRY, List.of("AT"),
                IdentifierType.UNLOADING_DATE, List.of("20260916|102"), IdentifierType.UNLOADING_COUNTRY, List.of("CH")));
    }

    @Test
    void identifierExpressionsOfFormatXmReadTheSameValuesFromDataSetAndUpload() {
        String dataset = Fixtures.read(XM_DIR.resolve(Path.of("testdata", "ds1c-road-cabotage.xml")));
        String upload = XM.render("identifier-upload", Map.of("requestId", "u-1", "datasetId", DATASET_ID,
                "gateId", GATE, "platformId", PLATFORM, "identifiers", XM.deriveIdentifiers(dataset)));
        Map<IdentifierType, List<String>> expected = new EnumMap<>(IdentifierType.class);
        Arrays.stream(IdentifierType.values()).forEach(type -> expected.put(type, List.of()));
        expected.putAll(Map.of(
                IdentifierType.TRANSPORT_MEANS, List.of("BAB132|PL"),
                IdentifierType.TRANSPORT_EQUIPMENT, List.of("LTC4712T|||", "PO4711T|||", "|DE||", "|PL||", "||TE|", "|||1", "|||2"),
                IdentifierType.CARRIER_ACCEPTANCE_DATE, List.of("2026-09-15T06:00:00Z|205"),
                IdentifierType.MODE_OF_TRANSPORT, List.of("3"), IdentifierType.TRANSPORT_MEANS_TYPE, List.of("3100"),
                IdentifierType.CARRIER_ACCEPTANCE_COUNTRY, List.of("DE"), IdentifierType.DELIVERY_COUNTRY, List.of("DE")));
        String uploaded = XM.parse(Fixtures.toPlatform(upload, Instant.now())).identifiers().orElseThrow();

        assertThat(XM.identifiers(dataset).values()).isEqualTo(expected);
        // the data set has no dangerous goods code; the upload derives it from the absence of dangerous goods details
        expected.put(IdentifierType.DANGEROUS_GOODS, List.of("2"));
        assertThat(XM.identifiers(uploaded).values()).isEqualTo(expected);
    }

    @Test
    void equipmentValuesOfFormatXmCountOnceSoThatAnUploadListingARepeatedValueOnceAgrees() {
        // both trailers of the cabotage data set have the same category
        String dataset = Fixtures.read(XM_DIR.resolve(Path.of("testdata", "ds1c-road-cabotage.xml")));
        String category = "<ram:TransportEquipmentCategoryParameterCode>TE</ram:TransportEquipmentCategoryParameterCode>";
        String identifiers = XM.deriveIdentifiers(dataset);
        String listedOnce = identifiers.replace(category + category, category);
        List<String> returned = XM.identifiers(dataset).get(IdentifierType.TRANSPORT_EQUIPMENT);

        assertThat(listedOnce).isNotEqualTo(identifiers);
        assertThat(XM.identifiers(listedOnce).get(IdentifierType.TRANSPORT_EQUIPMENT)).isEqualTo(returned);
        assertThat(IdentifierSet.agreeOnReturnedFields(XM.identifiers(identifiers).get(IdentifierType.TRANSPORT_EQUIPMENT), returned))
                .isTrue();
        assertThat(IdentifierSet.agreeOnReturnedFields(XM.identifiers(listedOnce).get(IdentifierType.TRANSPORT_EQUIPMENT), returned))
                .isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"UtilizedLogisticsTransportEquipment", "CarriedAssociatedTransportEquipment"})
    void dangerousGoodsDetailsOfTransportEquipmentMakeTheDangerousGoodsCodeOfFormatXmYes(String equipment) {
        String dataset = Fixtures.read(XM_DIR.resolve(Path.of("testdata", "ds1-road.xml")));
        String withDangerousGoods = dataset.replace("</ram:" + equipment + ">",
                "<ram:LoadedTransportDangerousGoods/></ram:" + equipment + ">");

        assertThat(XM.identifiers(XM.deriveIdentifiers(dataset)).get(IdentifierType.DANGEROUS_GOODS)).containsExactly("2");
        assertThat(XM.identifiers(XM.deriveIdentifiers(withDangerousGoods)).get(IdentifierType.DANGEROUS_GOODS)).containsExactly("1");
    }

    @ParameterizedTest
    @CsvSource({"P, '', true", "T, '', true", "U, '', true", "E, '', false", "E, Not found, true"})
    void onlyTheErrorStatusOfFormatXmRequiresAnErrorDescription(String status, String description, boolean passes) {
        String response = XM.render("data-response-error", Map.of("requestId", "req-1", "status", "404", "description", description))
                .replace("<ram:StatusCode>E</ram:StatusCode>", "<ram:StatusCode>" + status + "</ram:StatusCode>");
        String withoutBlankNote = description.isEmpty()
                ? Pattern.compile("<ram:IncludedNote>.*</ram:IncludedNote>", Pattern.DOTALL).matcher(response).replaceAll("")
                : response;

        assertThat(XM.validateSchema(withoutBlankNote)).isEmpty();
        assertThat(XM.validateRules(withoutBlankNote).isEmpty()).isEqualTo(passes);
    }

    @Test
    void loadFailsForIdentifierElementsTheDataSetSchemaDoesNotDeclare(@TempDir Path dir) {
        Path format = Fixtures.formatCopy(dir, "format.properties",
                properties -> properties.replace("identifier.MODE_OF_TRANSPORT.dataset=mode", "identifier.MODE_OF_TRANSPORT.dataset=modus"));

        assertThatThrownBy(() -> Format.load(format)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("identifier.MODE_OF_TRANSPORT.dataset names modus");
    }
}
