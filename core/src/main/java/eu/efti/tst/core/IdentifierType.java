package eu.efti.tst.core;

/**
 * Format-neutral identifiers of an identifier upload: those registered in the gate's registry of identifiers (Art.
 * 11(3) of Impl. Reg. (EU) 2024/1942) and those only the technical guidance adds (TGD Annex 1 ch. 4). How a value
 * is read from a message is defined by the format; values that belong together (e.g. an ID and its registration
 * country) form one value.
 */
public enum IdentifierType {
    /** eFTI618 with registration country eFTI620. */
    TRANSPORT_MEANS(true),
    /** eFTI374 with registration country eFTI578, category eFTI378 and sequence number eFTI987. */
    TRANSPORT_EQUIPMENT(true),
    /** eFTI448 with sequence number eFTI1000. */
    CARRIED_EQUIPMENT(true),
    /** eFTI39. */
    CARRIER_ACCEPTANCE_DATE(true),
    /** eFTI188. */
    ACTUAL_DELIVERY_DATE(true),
    /** eFTI581. */
    MODE_OF_TRANSPORT(true),
    /** eFTI1451. */
    DANGEROUS_GOODS(true),
    /** eFTI617. */
    TRANSPORT_MEANS_TYPE(false),
    /** eFTI450. */
    CARRIED_EQUIPMENT_CATEGORY(false),
    /** eFTI146. */
    CARRIER_ACCEPTANCE_COUNTRY(false),
    /** eFTI162. */
    DELIVERY_COUNTRY(false),
    /** eFTI583. */
    LOADING_DATE(false),
    /** eFTI908. */
    LOADING_COUNTRY(false),
    /** eFTI596. */
    UNLOADING_DATE(false),
    /** eFTI917. */
    UNLOADING_COUNTRY(false);

    private final boolean required;

    IdentifierType(boolean required) {
        this.required = required;
    }

    /**
     * Whether an upload must carry the identifier if the data set holds a value for it, as Art. 11(3) lists it. An
     * upload may omit the others, which only the technical guidance asks for, but a value it carries must be correct.
     */
    public boolean required() {
        return required;
    }
}
