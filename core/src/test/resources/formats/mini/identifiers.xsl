<?xml version="1.0" encoding="UTF-8"?>
<!-- Identifier structure of a data set: the elements xsd/identifiers.xsd declares, in its namespace -->
<xsl:stylesheet version="3.0"
                xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                xpath-default-namespace="urn:tst:mini:dataset">

  <xsl:variable name="identifiers" as="element()*" select="/shipment/(., acceptedAt, vehicle/(., plate, country, kind),
      equipment/(., id, country, category, seq, carried/(., id, seq)), delivery/(., at), mode, dangerous)"/>

  <xsl:template match="*[. intersect $identifiers]">
    <xsl:element name="{local-name()}" namespace="urn:tst:mini:identifiers">
      <xsl:copy-of select="@*"/>
      <xsl:apply-templates/>
    </xsl:element>
  </xsl:template>

  <xsl:template match="*"/>

  <xsl:template match="text()[not(normalize-space())][following-sibling::node()[1][self::* except $identifiers]]"/>
</xsl:stylesheet>
