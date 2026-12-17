<?xml version="1.0" encoding="UTF-8"?>
<!--
  Identifier set of an identifier upload (FTI004 ram:ParameterIDSetCriteria) derived from a data set
  (FTI010 SpecifiedSupplyChainConsignment). Holds a scope only if the data set has a value for it; the equipment
  scopes list the values of all equipment in data set order.
-->
<xsl:stylesheet version="3.0"
                xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                xmlns:xs="http://www.w3.org/2001/XMLSchema"
                xmlns:ram="urn:eu:move:eFTI:data:standard:ReusableAggregateBusinessInformationEntity:34"
                xmlns:udt="urn:eu:move:eFTI:data:standard:UnqualifiedDataType:34"
                exclude-result-prefixes="xs">

  <xsl:output omit-xml-declaration="yes"/>

  <xsl:template name="scope">
    <xsl:param name="name" as="xs:string"/>
    <xsl:param name="valueName" as="xs:string"/>
    <xsl:param name="values" as="xs:string*"/>
    <xsl:if test="exists($values)">
      <xsl:element name="ram:{$name}">
        <xsl:for-each select="$values">
          <xsl:element name="ram:{$valueName}">
            <xsl:value-of select="."/>
          </xsl:element>
        </xsl:for-each>
      </xsl:element>
    </xsl:if>
  </xsl:template>

  <xsl:template match="/*">
    <!-- An upload carries one transport means and mode, those of the first main carriage -->
    <xsl:variable name="mainCarriage" select="ram:MainCarriageLogisticsTransportMovement[1]"/>
    <xsl:variable name="equipment" select="ram:UtilizedLogisticsTransportEquipment"/>
    <xsl:variable name="carried" select="$equipment/ram:CarriedAssociatedTransportEquipment"/>
    <ram:ParameterIDSetCriteria>
      <xsl:for-each select="ram:CarrierAcceptanceDateTime/udt:DateTimeString">
        <ram:CarrierAcceptanceDateParameterScope>
          <ram:SpecifiedDateTime><xsl:copy-of select="." copy-namespaces="no"/></ram:SpecifiedDateTime>
        </ram:CarrierAcceptanceDateParameterScope>
      </xsl:for-each>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'CarrierAcceptanceCountryParameterScope'"/>
        <xsl:with-param name="valueName" select="'CountryID'"/>
        <xsl:with-param name="values" select="ram:CarrierAcceptanceLogisticsLocation/ram:PostalTradeAddress/ram:CountryID"/>
      </xsl:call-template>
      <xsl:for-each select="ram:DeliveryTransportEvent/ram:ActualOccurrenceDateTime/udt:DateTimeString">
        <ram:DeliveryDateParameterScope>
          <ram:SpecifiedDateTime><xsl:copy-of select="." copy-namespaces="no"/></ram:SpecifiedDateTime>
        </ram:DeliveryDateParameterScope>
      </xsl:for-each>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'DeliveryCountryParameterScope'"/>
        <xsl:with-param name="valueName" select="'CountryID'"/>
        <xsl:with-param name="values" select="ram:ConsigneeReceiptLogisticsLocation/ram:PostalTradeAddress/ram:CountryID"/>
      </xsl:call-template>
      <!-- Code list eFTI Yes/No Indicator: 1 = yes, 2 = no; yes if the consignment, a goods item, or a (carried)
           transport equipment holds dangerous goods details -->
      <ram:DangerousGoodsIndicationCodeParameterScope>
        <ram:DangerousGoodsIndicationParameterCode>
          <xsl:value-of select="if (exists(.//(ram:ApplicableTransportDangerousGoods | ram:LoadedTransportDangerousGoods)))
                                then '1' else '2'"/>
        </ram:DangerousGoodsIndicationParameterCode>
      </ram:DangerousGoodsIndicationCodeParameterScope>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'MainCarriageTransportMeansIDParameterScope'"/>
        <xsl:with-param name="valueName" select="'ID'"/>
        <xsl:with-param name="values" select="$mainCarriage/ram:UsedLogisticsTransportMeans/ram:ID"/>
      </xsl:call-template>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'MainCarriageModeCodeParameterScope'"/>
        <xsl:with-param name="valueName" select="'TransportModeParameterCode'"/>
        <xsl:with-param name="values" select="$mainCarriage/ram:ModeCode"/>
      </xsl:call-template>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'MainCarriageTransportMeansTypeCodeParameterScope'"/>
        <xsl:with-param name="valueName" select="'TransportMeansParameterCode'"/>
        <xsl:with-param name="values" select="$mainCarriage/ram:UsedLogisticsTransportMeans/ram:TypeCode"/>
      </xsl:call-template>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'TransportMeansRegistrationCountryParameterScope'"/>
        <xsl:with-param name="valueName" select="'CountryID'"/>
        <xsl:with-param name="values" select="$mainCarriage/ram:UsedLogisticsTransportMeans/ram:RegistrationTradeCountry/ram:ID"/>
      </xsl:call-template>
      <xsl:for-each select="$mainCarriage/ram:LoadingTransportEvent/ram:ActualOccurrenceDateTime/udt:DateTimeString">
        <ram:MainCarriageLoadingDateParameterScope>
          <ram:SpecifiedDateTime><xsl:copy-of select="." copy-namespaces="no"/></ram:SpecifiedDateTime>
        </ram:MainCarriageLoadingDateParameterScope>
      </xsl:for-each>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'MainCarriageLoadingCountryParameterScope'"/>
        <xsl:with-param name="valueName" select="'CountryID'"/>
        <xsl:with-param name="values" select="$mainCarriage/ram:LoadingTransportEvent/ram:OccurrenceLogisticsLocation/ram:PostalTradeAddress/ram:CountryID"/>
      </xsl:call-template>
      <xsl:for-each select="$mainCarriage/ram:UnloadingTransportEvent/ram:ActualOccurrenceDateTime/udt:DateTimeString">
        <ram:MainCarriageUnloadingDateParameterScope>
          <ram:SpecifiedDateTime><xsl:copy-of select="." copy-namespaces="no"/></ram:SpecifiedDateTime>
        </ram:MainCarriageUnloadingDateParameterScope>
      </xsl:for-each>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'MainCarriageUnloadingCountryParameterScope'"/>
        <xsl:with-param name="valueName" select="'CountryID'"/>
        <xsl:with-param name="values" select="$mainCarriage/ram:UnloadingTransportEvent/ram:OccurrenceLogisticsLocation/ram:PostalTradeAddress/ram:CountryID"/>
      </xsl:call-template>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'UsedTransportEquipmentIDParameterScope'"/>
        <xsl:with-param name="valueName" select="'ID'"/>
        <xsl:with-param name="values" select="$equipment/ram:ID"/>
      </xsl:call-template>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'UsedTransportEquipmentCategoryCodeParameterScope'"/>
        <xsl:with-param name="valueName" select="'TransportEquipmentCategoryParameterCode'"/>
        <xsl:with-param name="values" select="$equipment/ram:CategoryCode"/>
      </xsl:call-template>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'UsedTransportEquipmentRegistrationCountryParameterScope'"/>
        <xsl:with-param name="valueName" select="'CountryID'"/>
        <xsl:with-param name="values" select="$equipment/ram:RegistrationTradeCountry/ram:ID"/>
      </xsl:call-template>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'UsedTransportEquipmentSequenceNumberParameterScope'"/>
        <xsl:with-param name="valueName" select="'SequenceNumeric'"/>
        <xsl:with-param name="values" select="$equipment/ram:SequenceNumeric"/>
      </xsl:call-template>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'CarriedTransportEquipmentIDParameterScope'"/>
        <xsl:with-param name="valueName" select="'ID'"/>
        <xsl:with-param name="values" select="$carried/ram:ID"/>
      </xsl:call-template>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'CarriedTransportEquipmentCategoryCodeParameterScope'"/>
        <xsl:with-param name="valueName" select="'TransportEquipmentCategoryParameterCode'"/>
        <xsl:with-param name="values" select="$carried/ram:CategoryCode"/>
      </xsl:call-template>
      <xsl:call-template name="scope">
        <xsl:with-param name="name" select="'CarriedTransportEquipmentSequenceNumberParameterScope'"/>
        <xsl:with-param name="valueName" select="'SequenceNumeric'"/>
        <xsl:with-param name="values" select="$carried/ram:SequenceNumeric"/>
      </xsl:call-template>
    </ram:ParameterIDSetCriteria>
  </xsl:template>
</xsl:stylesheet>
