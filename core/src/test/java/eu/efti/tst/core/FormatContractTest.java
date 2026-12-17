package eu.efti.tst.core;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import org.w3c.dom.Attr;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the runner and the checks rely on in every format folder ({@code ../formats/*} and the synthetic test format),
 * independent of its element names.
 */
class FormatContractTest {

    private static final Path TEST_DATA_DIR = Path.of("..", "testdata");
    private static final Pattern STATEMENT_CODE = Pattern.compile("<(\\w+:)?(?i:s)tatementCode>");
    private static final Pattern STATEMENT = Pattern.compile("\\s*<(\\w+:)?(?i:c)onfirmedDocumentAuthentication>\\s*"
            + "<(\\w+:)?(?i:s)tatementCode>[^<]*</(\\w+:)?(?i:s)tatementCode>\\s*</(\\w+:)?(?i:c)onfirmedDocumentAuthentication>");
    private static final Map<Path, Format> LOADED = new ConcurrentHashMap<>();
    private static final List<String> ATTACHMENT_TEMPLATES = List.of("follow-up-with-attachment", "follow-up-attachment-only");
    private static final Map<String, MessageKind> REGULAR_TEMPLATES = Map.of(
            "data-request", MessageKind.DATA_REQUEST, "follow-up", MessageKind.FOLLOW_UP,
            "upload-status-success", MessageKind.UPLOAD_STATUS, "upload-status-error", MessageKind.UPLOAD_STATUS,
            "identifier-upload", MessageKind.IDENTIFIER_UPLOAD, "data-response-success", MessageKind.DATA_RESPONSE,
            "data-response-error", MessageKind.DATA_RESPONSE, "follow-up-ack-success", MessageKind.FOLLOW_UP_ACK,
            "follow-up-ack-error", MessageKind.FOLLOW_UP_ACK);

    static Stream<Path> formats() throws IOException {
        try (Stream<Path> folders = Files.list(Path.of("..", "formats"))) {
            return Stream.concat(folders.filter(folder -> Files.exists(folder.resolve("format.properties"))).toList().stream(),
                    Stream.of(Fixtures.FORMAT_DIR));
        }
    }

    private static Properties properties(Path formatDir) {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(formatDir.resolve("format.properties"))) {
            properties.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return properties;
    }

    /** The formats whose subset annotations come from a file instead of the XSD. */
    static Stream<Path> formatsWithAnnotationFile() throws IOException {
        return formats().filter(dir -> properties(dir).containsKey("annotation.file"));
    }

    static Stream<Path> formatsWithMessageId() throws IOException {
        return formats().filter(dir -> properties(dir).containsKey("field.messageId"));
    }

    private static List<Path> testDataFiles(Path formatDir) {
        try (Stream<Path> files = Files.list(formatDir.resolve("testdata"))) {
            return files.filter(file -> file.toString().endsWith(".xml")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String nameOf(Path testData) {
        return testData.getFileName().toString().replaceFirst("\\.xml$", "");
    }

    /** The subsets per test data set of the catalogue, which the synthetic format has no part in. */
    private static Map<String, Set<String>> catalogued() {
        JsonNode datasets = YAMLMapper.builder().build().readTree(TEST_DATA_DIR.resolve("datasets.yml").toFile()).get("datasets");
        return datasets.valueStream().filter(dataset -> dataset.has("testData")).collect(Collectors.toMap(
                dataset -> dataset.get("testData").asString(),
                dataset -> dataset.get("subsets").valueStream().map(JsonNode::asString).collect(Collectors.toSet())));
    }

    private static Set<String> subsetsOf(Path formatDir, Path testData) {
        return formatDir.equals(Fixtures.FORMAT_DIR) ? Set.of("S1", "S2") : catalogued().get(nameOf(testData));
    }

    /** Every test data set of every format, with the subsets it is designed for. */
    static Stream<Arguments> testData() throws IOException {
        return formats().flatMap(dir -> testDataFiles(dir).stream().map(file -> Arguments.of(dir, file, subsetsOf(dir, file))));
    }

    /** The test data sets of the real formats, each with the operator's values. */
    static Stream<Arguments> realTestData() throws IOException {
        return formats().filter(dir -> !dir.equals(Fixtures.FORMAT_DIR))
                .flatMap(dir -> testDataFiles(dir).stream().map(file -> Arguments.of(dir, file)));
    }

    /** The test data sets holding a signature or stamp statement code, which the platform assigns itself. */
    static Stream<Arguments> testDataWithStatementCodes() throws IOException {
        return testData().filter(arguments -> STATEMENT_CODE.matcher(Fixtures.read((Path) arguments.get()[1])).find());
    }

    private static List<Path> operatorValues() throws IOException {
        try (Stream<Path> files = Files.list(TEST_DATA_DIR)) {
            return files.filter(file -> file.toString().endsWith(".md") && !file.endsWith("README.md")).sorted().toList();
        }
    }

    /** The markdown of a test data set: the one its file name starts with, e.g. ds1-road.md for ds1-road-dg.xml. */
    private static List<Path> operatorValuesOf(Path testData) throws IOException {
        String name = nameOf(testData);
        return operatorValues().stream().filter(file -> {
            String stem = file.getFileName().toString().replaceFirst("\\.md$", "");
            return name.equals(stem) || name.startsWith(stem + "-");
        }).toList();
    }

    /** The values of the element and its descendants, with the path of local names below the root of each. */
    private static Stream<Map.Entry<String, String>> leafValues(Element element, String path) {
        Stream<Map.Entry<String, String>> attributes = IntStream.range(0, element.getAttributes().getLength())
                .mapToObj(i -> (Attr) element.getAttributes().item(i))
                .filter(attribute -> !attribute.getName().startsWith("xmlns"))
                .map(attribute -> Map.entry(path, attribute.getValue()));
        NodeList children = element.getChildNodes();
        List<Element> elements = IntStream.range(0, children.getLength()).mapToObj(children::item)
                .filter(Element.class::isInstance).map(Element.class::cast).toList();
        return Stream.concat(attributes, elements.isEmpty()
                ? Stream.of(Map.entry(path, element.getTextContent().strip()))
                : elements.stream().flatMap(child -> leafValues(child, (path.isEmpty() ? "" : path + "/") + child.getLocalName())));
    }

    private static Element rootOf(Path xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(xml.toFile()).getDocumentElement();
    }

    private static Stream<Element> children(Element parent, String localName) {
        return Xml.childElements(parent).stream().filter(child -> child.getLocalName().equals(localName));
    }

    private static String typeKey(String namespace, String name) {
        return "{" + namespace + "}" + name;
    }

    /** Collects the global complex types of the XSD and of the XSDs it imports or includes. */
    private static void collectComplexTypes(Path xsd, Map<String, Element> types, Set<Path> visited) {
        if (!visited.add(xsd.normalize())) {
            return;
        }
        Element schema = Xml.parse(xsd).getDocumentElement();
        children(schema, "complexType").forEach(type ->
                types.put(typeKey(schema.getAttribute("targetNamespace"), type.getAttribute("name")), type));
        Stream.of("import", "include").flatMap(kind -> children(schema, kind))
                .forEach(reference -> collectComplexTypes(xsd.resolveSibling(reference.getAttribute("schemaLocation")), types, visited));
    }

    private static Stream<Element> elementDeclarations(Element contentModel) {
        return Xml.childElements(contentModel).stream().flatMap(child -> switch (child.getLocalName()) {
            case "element" -> Stream.of(child);
            case "sequence", "choice", "all" -> elementDeclarations(child);
            default -> Stream.empty();
        });
    }

    /** The declarations of the child elements of an element declaration, none if its type is simple. */
    private static Stream<Element> childDeclarations(Element declaration, Map<String, Element> types) {
        String type = declaration.getAttribute("type");
        int colon = type.indexOf(':');
        Stream<Element> complexType = type.isEmpty() ? children(declaration, "complexType") : Stream.ofNullable(types.get(
                typeKey(declaration.lookupNamespaceURI(colon < 0 ? null : type.substring(0, colon)), type.substring(colon + 1))));
        return complexType.flatMap(FormatContractTest::elementDeclarations);
    }

    /** The documented ID of every element declared below the declaration, each with the path of its element. */
    private static Stream<Map.Entry<String, String>> documentedIds(Element declaration, String path, String idElement,
                                                                   Map<String, Element> types) {
        return childDeclarations(declaration, types).flatMap(child -> {
            String childPath = path + "/" + child.getAttribute("name");
            Stream<Map.Entry<String, String>> id = children(child, "annotation")
                    .flatMap(annotation -> children(annotation, "documentation"))
                    .flatMap(documentation -> children(documentation, idElement))
                    .map(documented -> Map.entry(documented.getTextContent().strip(), childPath));
            return Stream.concat(id, documentedIds(child, childPath, idElement, types));
        });
    }

    private static boolean containsToken(String text, String value) {
        return Pattern.compile("(?<![\\p{L}\\p{N}-])" + Pattern.quote(value) + "(?![\\p{L}\\p{N}-])").matcher(text).find();
    }

    private static Format format(Path dir) {
        return LOADED.computeIfAbsent(dir, Format::load);
    }

    static Stream<Path> formatsWithAttachments() throws IOException {
        return formats().filter(dir -> ATTACHMENT_TEMPLATES.stream().anyMatch(format(dir)::hasTemplate));
    }

    private static String dataResponse(Format format, String dataset) {
        return format.render("data-response-success", Map.of("requestId", "req-1", "gateId", Fixtures.GATE,
                "platformId", Fixtures.PLATFORM, "datasetId", Fixtures.DATASET_ID, "dataset", dataset));
    }

    private static Map<String, String> allValues(Path dir) {
        Format format = format(dir);
        Path testData = testDataFiles(dir).getFirst();
        String dataset = Fixtures.read(testData);
        return Map.ofEntries(
                Map.entry("requestId", "req-1"), Map.entry("referencedRequestId", "req-0"),
                Map.entry("gateId", Fixtures.GATE), Map.entry("platformId", Fixtures.PLATFORM),
                Map.entry("datasetId", Fixtures.DATASET_ID),
                Map.entry("subsetIds", String.join(" ", subsetsOf(dir, testData))),
                Map.entry("message", "Please check"), Map.entry("status", format.notFoundStatus()),
                Map.entry("attachment", Base64.getEncoder().encodeToString("%PDF-1.4 attachment".getBytes())),
                Map.entry("description", "Not found"), Map.entry("dataset", dataset),
                Map.entry("identifiers", format.deriveIdentifiers(dataset)));
    }

    private static ParsedMessage parse(Format format, String xml) {
        return format.parse(Fixtures.toPlatform(xml, Instant.now()));
    }

    @ParameterizedTest
    @MethodSource("formats")
    void regularTemplatesRenderValidMessagesOfTheirKind(Path dir) {
        Format format = format(dir);
        Map<String, String> values = allValues(dir);

        REGULAR_TEMPLATES.forEach((template, kind) -> {
            String xml = format.render(template, values);
            assertThat(parse(format, xml).kind()).as(template).isEqualTo(kind);
            assertThat(format.validateSchema(xml)).as(template).isEmpty();
            assertThat(format.validateRules(xml)).as(template).isEmpty();
        });
    }

    @ParameterizedTest
    @MethodSource("formatsWithAttachments")
    void attachmentTemplatesRenderValidFollowUpsWithTheReferencesOfTheRegularOne(Path dir) {
        Format format = format(dir);
        Map<String, String> values = allValues(dir);
        ParsedMessage regular = parse(format, format.render("follow-up", values));

        // rendering fails if the format provides only one of them
        Map<String, ParsedMessage> followUps = ATTACHMENT_TEMPLATES.stream()
                .collect(Collectors.toMap(template -> template, template -> parse(format, format.render(template, values))));

        followUps.forEach((template, message) -> {
            String xml = message.record().payload();
            assertThat(message.kind()).as(template).isEqualTo(MessageKind.FOLLOW_UP);
            assertThat(format.validateSchema(xml)).as(template).isEmpty();
            assertThat(format.validateRules(xml)).as(template).isEmpty();
            assertThat(xml).as(template).contains(values.get("attachment"));
            assertThat(List.of(message.requestId(), message.referencedRequestId(), message.gateId(), message.platformId(),
                    message.datasetId())).as(template).containsExactly(regular.requestId(), regular.referencedRequestId(),
                    regular.gateId(), regular.platformId(), regular.datasetId());
        });
        assertThat(followUps.get("follow-up-with-attachment").message()).isEqualTo(regular.message()).isPresent();
        assertThat(followUps.get("follow-up-attachment-only").message()).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("formatsWithMessageId")
    void regularAndAttachmentTemplatesCarryANewMessageInstanceIdPerRendering(Path dir) {
        Format format = format(dir);
        Map<String, String> values = allValues(dir);

        Stream.concat(REGULAR_TEMPLATES.keySet().stream(), ATTACHMENT_TEMPLATES.stream().filter(format::hasTemplate)).forEach(template -> {
            Optional<String> messageId = parse(format, format.render(template, values)).messageId();
            assertThat(messageId).as(template).isPresent();
            assertThat(parse(format, format.render(template, values)).messageId()).as(template).isNotEqualTo(messageId);
        });
    }

    @ParameterizedTest
    @MethodSource("formats")
    void successTemplatesAndErrorStatusCodesAgreeWithTheSuccessCodes(Path dir) {
        Format format = format(dir);
        Map<String, String> values = new HashMap<>(allValues(dir));

        for (String prefix : List.of("upload-status", "data-response", "follow-up-ack")) {
            assertThat(parse(format, format.render(prefix + "-success", values)).success()).as(prefix).isTrue();
            for (String status : List.of(format.invalidRequestStatus(), format.notFoundStatus())) {
                values.put("status", status);
                assertThat(parse(format, format.render(prefix + "-error", values)).success()).as(prefix).isFalse();
            }
        }
    }

    @ParameterizedTest
    @MethodSource("formats")
    void invalidFaultTemplatesKeepAllReferencesButViolateTheSchema(Path dir) {
        Format format = format(dir);

        Map.of("data-request-invalid", "data-request", "follow-up-invalid", "follow-up").forEach((template, regularTemplate) -> {
            ParsedMessage message = parse(format, format.render(template, allValues(dir)));
            ParsedMessage regular = parse(format, format.render(regularTemplate, allValues(dir)));
            assertThat(format.validateSchema(message.record().payload())).as(template).isNotEmpty();
            // a follow-up may carry the request ID of the data request it refers to as its only one
            assertThat(message.requestId()).as(template).isPresent().isEqualTo(regular.requestId());
            assertThat(message.referencedRequestId()).as(template).isEqualTo(regular.referencedRequestId());
            assertThat(message.gateId()).as(template).contains(Fixtures.GATE);
            assertThat(message.platformId()).as(template).contains(Fixtures.PLATFORM);
            assertThat(message.datasetId()).as(template).contains(Fixtures.DATASET_ID);
        });
    }

    @ParameterizedTest
    @MethodSource("formats")
    void faultTemplatesWithoutRequestIdLackEveryValueAResponseMayEcho(Path dir) {
        Format format = format(dir);

        for (String template : List.of("data-request-missing-request-id", "follow-up-missing-request-id")) {
            ParsedMessage message = parse(format, format.render(template, allValues(dir)));
            assertThat(format.validateSchema(message.record().payload())).as(template).isNotEmpty();
            assertThat(message.requestId()).as(template).isEmpty();
            // otherwise the platform could build a correlatable response, which T-NEG-02/06 then require to be an error
            assertThat(format.acceptedEchoes(message)).as(template).isEmpty();
            assertThat(message.datasetId()).as(template).contains(Fixtures.DATASET_ID);
        }
    }

    @ParameterizedTest
    @MethodSource("formats")
    void faultTemplatesThatAreNoMessageOfTheFormatLeaveNothingToEcho(Path dir) {
        Format format = format(dir);

        ParsedMessage notWellFormed = parse(format, format.render("data-request-not-well-formed", allValues(dir)));
        ParsedMessage foreignNamespace = parse(format, format.render("data-request-foreign-namespace", allValues(dir)));

        assertThat(notWellFormed.malformation()).isPresent();
        assertThat(foreignNamespace.malformation()).isEmpty();
        assertThat(List.of(notWellFormed, foreignNamespace)).allSatisfy(message -> {
            assertThat(message.kind()).isEqualTo(MessageKind.UNKNOWN);
            // so T-NEG-02 accepts no response to them as well
            assertThat(format.acceptedEchoes(message)).isEmpty();
            assertThat(format.correlationKey(message)).isEmpty();
        });
    }

    @ParameterizedTest
    @MethodSource("formats")
    void unknownSubsetFaultTemplateAddsOneSubsetTheFormatDoesNotKnow(Path dir) {
        Format format = format(dir);
        Map<String, String> values = allValues(dir);

        ParsedMessage message = parse(format, format.render("data-request-unknown-subset", values));

        assertThat(message.kind()).isEqualTo(MessageKind.DATA_REQUEST);
        // a format whose schema restricts subset IDs to a code list states that as limitation
        if (format.limitation("T-NEG-05").isEmpty()) {
            assertThat(format.validateSchema(message.record().payload())).isEmpty();
        }
        assertThat(format.validateRules(message.record().payload())).isEmpty();
        assertThat(message.subsetIds()).containsAll(List.of(values.get("subsetIds").split(" ")));
        assertThat(format.subsets()).containsAll(List.of(values.get("subsetIds").split(" ")));
        assertThat(message.subsetIds()).filteredOn(id -> !format.subsets().contains(id)).hasSize(1);
    }

    @ParameterizedTest
    @MethodSource("realTestData")
    void operatorValuesHoldEveryValueOfTheTestDataThatThePlatformDoesNotSet(Path dir, Path file) throws Exception {
        assertThat(operatorValuesOf(file)).as("markdown of " + file).hasSize(1);
        String markdown = Files.readString(operatorValuesOf(file).getFirst());
        String values = markdown.substring(Math.max(markdown.indexOf("## Values"), 0));
        Set<String> ignored = format(dir).roundTripIgnored();

        assertThat(leafValues(rootOf(file), ""))
                .filteredOn(leaf -> ignored.stream().noneMatch(path -> leaf.getKey().equals(path) || leaf.getKey().startsWith(path + "/")))
                .isNotEmpty()
                .allSatisfy(leaf -> assertThat(containsToken(values, leaf.getValue())).as(leaf.getKey() + " = " + leaf.getValue()).isTrue());
    }

    @ParameterizedTest
    @MethodSource("realTestData")
    void responseWithoutTheValuesHoldingNonAsciiCharactersFailsTheRoundTrip(Path dir, Path file) {
        Format format = format(dir);
        Set<String> subsets = subsetsOf(dir, file);
        String dataset = Fixtures.read(file);
        String withoutNonAscii = dataset.replaceAll("\\s*<([\\w:]+)[^>]*>[^<]*[^\\x00-\\x7F<][^<]*</\\1>", "");

        assertThat(format.roundTrip(dataset, format.filterBySubsets(withoutNonAscii, subsets), subsets).differences()).isNotEmpty();
    }

    @ParameterizedTest
    @MethodSource("formats")
    void everyDataSetOfTheCatalogueHasTestDataInTheFormatAndViceVersa(Path dir) {
        if (!dir.equals(Fixtures.FORMAT_DIR)) {
            assertThat(testDataFiles(dir)).extracting(FormatContractTest::nameOf).containsExactlyInAnyOrderElementsOf(catalogued().keySet());
        }
    }

    @ParameterizedTest
    @MethodSource("testData")
    void testDataIsValidAndCompleteForItsSubsets(Path dir, Path file, Set<String> subsets) {
        Format format = format(dir);
        String dataset = Fixtures.read(file);
        String filtered = format.filterBySubsets(dataset, subsets);
        String response = dataResponse(format, filtered);

        assertThat(format.validateSchema(dataResponse(format, dataset))).isEmpty();
        assertThat(format.validateSchema(response)).isEmpty();
        assertThat(format.validateRules(response)).isEmpty();
        assertThat(format.compositionViolations(filtered, subsets)).isEmpty();
        assertThat(format.roundTrip(dataset, filtered, subsets).differences()).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("testDataWithStatementCodes")
    void responseWithoutTheStatementCodesThePlatformAssignsPasses(Path dir, Path file, Set<String> subsets) {
        Format format = format(dir);
        String dataset = Fixtures.read(file);
        String filtered = format.filterBySubsets(STATEMENT.matcher(dataset).replaceAll(""), subsets);

        assertThat(STATEMENT_CODE.matcher(filtered).find()).isFalse();
        assertThat(format.validateSchema(dataResponse(format, filtered))).isEmpty();
        assertThat(format.compositionViolations(filtered, subsets)).isEmpty();
        assertThat(format.roundTrip(dataset, filtered, subsets).differences()).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("formats")
    void errorAcknowledgementWithoutDescriptionPassesTheRules(Path dir) {
        Format format = format(dir);
        Map<String, String> values = new HashMap<>(allValues(dir));
        values.put("description", "");

        assertThat(format.validateRules(format.render("follow-up-ack-error", values))).isEmpty();
        assertThat(format.validateRules(format.render("data-response-error", values))).singleElement()
                .satisfies(violation -> assertThat(violation.toString()).contains("does not carry an error description"));
    }

    @ParameterizedTest
    @MethodSource("testData")
    void identifiersOfTheDerivedUploadEqualThoseOfTheTestData(Path dir, Path file, Set<String> subsets) {
        Format format = format(dir);
        String dataset = Fixtures.read(file);
        String upload = format.render("identifier-upload", Map.of("requestId", "u-1", "datasetId", Fixtures.DATASET_ID,
                "gateId", Fixtures.GATE, "platformId", Fixtures.PLATFORM, "identifiers", format.deriveIdentifiers(dataset)));
        IdentifierSet fromDataset = format.identifiers(dataset);
        IdentifierSet fromUpload = format.identifiers(parse(format, upload).identifiers().orElseThrow());

        assertThat(format.validateSchema(upload)).isEmpty();
        assertThat(format.validateRules(upload)).isEmpty();
        assertThat(fromDataset.get(IdentifierType.MODE_OF_TRANSPORT)).isNotEmpty();
        assertThat(fromUpload.get(IdentifierType.DANGEROUS_GOODS)).isNotEmpty();
        // a format whose data set holds no dangerous goods code derives it for the upload from other elements
        assertThat(IdentifierType.values())
                .filteredOn(type -> type != IdentifierType.DANGEROUS_GOODS || !fromDataset.get(type).isEmpty())
                .allSatisfy(type -> assertThat(fromUpload.get(type)).as(type.toString()).isEqualTo(fromDataset.get(type)));
        assertThat(fromDataset.values()).containsOnlyKeys(Arrays.asList(IdentifierType.values()));
        assertThat(format.identifiers(format.filterBySubsets(dataset, subsets)).values())
                .containsOnlyKeys(Arrays.asList(IdentifierType.values()));
    }

    /** The data set without the elements at the path (local names below the root). */
    private static String without(String dataset, List<String> path) {
        Element root = Xml.parse(dataset).getDocumentElement();
        List<Element> elements = List.of(root);
        for (String name : path) {
            elements = elements.stream().flatMap(element -> Xml.childElements(element).stream())
                    .filter(child -> child.getLocalName().equals(name)).toList();
        }
        elements.forEach(element -> element.getParentNode().removeChild(element));
        return Xml.serialize(root);
    }

    /**
     * Subset statuses are looked up by documented ID alone: an ID without entry would silently belong to no subset,
     * and an ID documented for several elements would give all of them the same statuses.
     */
    @ParameterizedTest
    @MethodSource("formatsWithAnnotationFile")
    void annotationFileHasOneEntryPerDocumentedIdOfTheDataSetAndEveryIdBelongsToOneElement(Path dir) {
        Properties properties = properties(dir);
        Path xsd = dir.resolve(properties.getProperty("dataset.xsd"));
        Map<String, Element> types = new HashMap<>();
        collectComplexTypes(xsd, types, new HashSet<>());
        Element dataset = Xml.parse(xsd).getDocumentElement();
        for (String name : properties.getProperty("dataset.element").split("/")) {
            Stream<Element> declarations = dataset.getLocalName().equals("schema") ? children(dataset, "element")
                    : childDeclarations(dataset, types);
            dataset = declarations.filter(declaration -> declaration.getAttribute("name").equals(name)).findFirst().orElseThrow();
        }
        Map<String, List<String>> pathsById = documentedIds(dataset, "", properties.getProperty("annotation.documentedId"), types)
                .collect(Collectors.groupingBy(Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        Element annotations = Xml.parse(dir.resolve(properties.getProperty("annotation.file"))).getDocumentElement();
        List<String> entries = children(annotations, properties.getProperty("annotation.element"))
                .map(entry -> entry.getAttribute(properties.getProperty("annotation.id"))).toList();

        assertThat(pathsById.keySet()).containsExactlyInAnyOrderElementsOf(entries);
        assertThat(pathsById).allSatisfy((id, paths) -> assertThat(paths).as(id).hasSize(1));
    }

    @ParameterizedTest
    @MethodSource("testData")
    void identifierFieldsComeFromTheDataSetElementsTheFormatNamesForThem(Path dir, Path file) {
        Format format = format(dir);
        String dataset = Fixtures.read(file);
        Properties properties = properties(dir);

        for (IdentifierType type : IdentifierType.values()) {
            List<String> paths = Arrays.stream(properties.getProperty("identifier." + type + ".dataset", "").split(",", -1))
                    .map(String::strip).toList();
            for (int field = 0; field < paths.size(); field++) {
                if (!paths.get(field).isEmpty()) {
                    String withoutElement = without(dataset, List.of(paths.get(field).split("/")));
                    assertThat(IdentifierSet.nonEmptyFields(format.identifiers(withoutElement).get(type)))
                            .as(type + " field " + field).doesNotContain(field);
                }
            }
        }
    }
}
