<?xml version="1.0" encoding="UTF-8"?>
<!--
  Identifier consignment of a data set, as an identifier upload carries it: the elements the identifier XSD
  (xsd/consignment-identifier.xsd) declares, in its namespace, in the order and with the indentation of the data set.
-->
<xsl:stylesheet version="3.0"
                xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                xpath-default-namespace="http://efti.eu/v1/consignment/common">

  <xsl:variable name="identifiers" as="element()*" select="/consignment/(.,
      carrierAcceptanceDateTime,
      deliveryEvent/(., actualOccurrenceDateTime),
      mainCarriageTransportMovement/(., dangerousGoodsIndicator, modeCode, usedTransportMeans/(., id, registrationCountry/(., code))),
      usedTransportEquipment/(., carriedTransportEquipment/(., id, sequenceNumber), categoryCode, id, registrationCountry/(., code),
        sequenceNumber))"/>

  <xsl:template match="*[. intersect $identifiers]">
    <xsl:element name="{local-name()}" namespace="http://efti.eu/v1/consignment/identifier">
      <xsl:copy-of select="@*"/>
      <xsl:apply-templates/>
    </xsl:element>
  </xsl:template>

  <xsl:template match="*"/>

  <!-- the indentation of an element that is left out -->
  <xsl:template match="text()[not(normalize-space())][following-sibling::node()[1][self::* except $identifiers]]"/>
</xsl:stylesheet>
