<?xml version="1.0" encoding="UTF-8"?>
<!--
  Pseudo platform: consignee signature (goods delivered) on a data set of this format. Sets the actual delivery
  date (eFTI188, DeliveryTransportEvent/ActualOccurrenceDateTime, format 102 = CCYYMMDD, the only one the schema
  allows there) to the date of $signatureTime and leaves everything else unchanged.
-->
<xsl:stylesheet version="3.0"
                xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                xmlns:xs="http://www.w3.org/2001/XMLSchema"
                xmlns:rsm="urn:eu:move:eFTI:data:standard:FTI010GetCmdsResponse:1"
                xmlns:ram="urn:eu:move:eFTI:data:standard:ReusableAggregateBusinessInformationEntity:34"
                xmlns:udt="urn:eu:move:eFTI:data:standard:UnqualifiedDataType:34"
                exclude-result-prefixes="xs rsm">

  <xsl:param name="signatureTime" as="xs:dateTime" required="yes"/>

  <xsl:mode on-no-match="shallow-copy"/>

  <xsl:variable name="actualDeliveryDate" as="element()">
    <ram:ActualOccurrenceDateTime>
      <udt:DateTimeString format="102">
        <xsl:value-of select="format-dateTime($signatureTime, '[Y0001][M01][D01]')"/>
      </udt:DateTimeString>
    </ram:ActualOccurrenceDateTime>
  </xsl:variable>

  <!-- ActualOccurrenceDateTime is the first element of a TransportEvent -->
  <xsl:template match="/rsm:SpecifiedSupplyChainConsignment/ram:DeliveryTransportEvent">
    <xsl:copy>
      <xsl:apply-templates select="@*"/>
      <xsl:sequence select="$actualDeliveryDate"/>
      <xsl:apply-templates select="node() except ram:ActualOccurrenceDateTime"/>
    </xsl:copy>
  </xsl:template>

  <!-- Children of a consignment that follow DeliveryTransportEvent in the schema's sequence: a new
       DeliveryTransportEvent goes before the first of them (repeating that child's indentation) -->
  <xsl:variable name="followingDelivery" as="xs:string+" select="('TransportEvent',
    'IncludedSupplyChainConsignmentItem', 'UtilizedLogisticsTransportEquipment', 'MainCarriageLogisticsTransportMovement',
    'PreCarriageLogisticsTransportMovement', 'OnCarriageLogisticsTransportMovement',
    'SpecifiedLogisticsTransportMovement', 'TransportService', 'ApplicableLogisticsServiceCharge',
    'TransportLogisticsPackage', 'AssociatedTradeParty', 'NatureIdentificationTransportCargo',
    'ApplicableCrossBorderRegulatoryProcedure', 'ApplicableTransportDangerousGoods',
    'ConsignorProvidedBorderClearanceTransportInstructions', 'SpecifiedLogisticsRiskAnalysisResult',
    'NotifiedTransportationWasteMaterial')"/>

  <xsl:template match="/rsm:SpecifiedSupplyChainConsignment[not(ram:DeliveryTransportEvent)]">
    <xsl:variable name="next" select="*[local-name() = $followingDelivery][1]"/>
    <xsl:variable name="tail" select="$next | $next/following-sibling::node()"/>
    <xsl:copy>
      <xsl:apply-templates select="@*, node() except $tail"/>
      <ram:DeliveryTransportEvent>
        <xsl:sequence select="$actualDeliveryDate"/>
      </ram:DeliveryTransportEvent>
      <xsl:sequence select="$next/preceding-sibling::node()[1][self::text()]"/>
      <xsl:apply-templates select="$tail"/>
    </xsl:copy>
  </xsl:template>
</xsl:stylesheet>
