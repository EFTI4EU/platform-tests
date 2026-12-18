<?xml version="1.0" encoding="UTF-8"?>
<!--
  Context-free rules for the messages a platform sends (eFTI XML schema V1.0.0 beta).
  Each assertion carries the ID of the test case it belongs to in @role, so that a failed assertion maps to a
  finding of that test case. Rules that need other messages or the test context are implemented in code.
-->
<sch:schema xmlns:sch="http://purl.oclc.org/dsdl/schematron" queryBinding="xslt3">
  <sch:title>eFTI platform messages (xm-v1.0-beta)</sch:title>

  <sch:ns prefix="fti004" uri="urn:eu:move:eFTI:data:standard:FTI004UploadIdentifierRequest:1"/>
  <sch:ns prefix="fti010" uri="urn:eu:move:eFTI:data:standard:FTI010GetCmdsResponse:1"/>
  <sch:ns prefix="ram" uri="urn:eu:move:eFTI:data:standard:ReusableAggregateBusinessInformationEntity:34"/>
  <sch:ns prefix="udt" uri="urn:eu:move:eFTI:data:standard:UnqualifiedDataType:34"/>
  <sch:ns prefix="xs" uri="http://www.w3.org/2001/XMLSchema"/>

  <!-- Status codes meaning success; the validator passes status.success of format.properties -->
  <sch:let name="successStatus" value="('C')"/>
  <!-- RFC 9562 UUID version 4 (version nibble 4, variant 10xx); hex digits are case-insensitive on input -->
  <sch:let name="uuidV4" value="'^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$'"/>

  <sch:pattern id="dataset-id">
    <sch:rule context="/fti004:FTI004UploadIdentifierRequest/fti004:EFTIIDInformation/ram:UniqueIDSetUniqueIDSet/ram:DatasetID">
      <sch:assert role="T-DAT-01" test="matches(normalize-space(.), $uuidV4)">
        The data set ID '<sch:value-of select="."/>' is not a UUID version 4 (RFC 9562).
      </sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- The XSD only limits the length of a date and the format code. A value not matching its format code stays
       unchanged by replace() and therefore cannot be cast either. -->
  <sch:pattern id="date-values">
    <sch:rule context="udt:DateTimeString[@format = ('102', '203', '205', '207')]">
      <sch:let name="value" value="normalize-space(.)"/>
      <sch:let name="isoDateTime" value="
        if (@format = '102') then replace($value, '^(\d{4})(\d{2})(\d{2})$', '$1-$2-$3T00:00:00')
        else if (@format = '203') then replace($value, '^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})$', '$1-$2-$3T$4:$5:00')
        else if (@format = '205') then replace($value, '^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})([+\-]\d{2})(\d{2})$', '$1-$2-$3T$4:$5:00$6:$7')
        else replace($value, '^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})([+\-]\d{2})(\d{2})$', '$1-$2-$3T$4:$5:$6$7:$8')"/>
      <sch:assert role="T-DAT-01" test="$isoDateTime castable as xs:dateTime">
        The value '<sch:value-of select="."/>' of <sch:value-of select="local-name(..)"/> is not a real date and time in
        format code <sch:value-of select="@format"/> (102 = CCYYMMDD, 203 = CCYYMMDDHHMM, 205 = CCYYMMDDHHMMZHHMM,
        207 = CCYYMMDDHHMMSSZHHMM).
      </sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="status-logic">
    <sch:rule context="/fti010:FTI010GetCmdsResponse[fti010:ExchangedDocument/ram:StatusCode = $successStatus]">
      <sch:assert role="T-DAT-02" test="exists(fti010:SpecifiedSupplyChainConsignment)">
        A data response with success status '<sch:value-of select="fti010:ExchangedDocument/ram:StatusCode"/>' does not
        carry the data set.
      </sch:assert>
      <sch:assert role="T-DAT-02" test="empty(fti010:ExchangedDocument/ram:IncludedNote)">
        A data response with success status '<sch:value-of select="fti010:ExchangedDocument/ram:StatusCode"/>' carries
        an error description.
      </sch:assert>
    </sch:rule>
    <!-- Only the error status requires an error description; for the other statuses it is optional -->
    <sch:rule context="/fti010:FTI010GetCmdsResponse">
      <sch:assert role="T-DAT-02" test="fti010:ExchangedDocument/ram:StatusCode != 'E'
          or normalize-space(string-join(fti010:ExchangedDocument/ram:IncludedNote/ram:Content)) != ''">
        A data response with status '<sch:value-of select="fti010:ExchangedDocument/ram:StatusCode"/>' does not carry
        an error description.
      </sch:assert>
      <sch:assert role="T-DAT-02" test="empty(fti010:SpecifiedSupplyChainConsignment)">
        A data response with status '<sch:value-of select="fti010:ExchangedDocument/ram:StatusCode"/>' carries a data
        set.
      </sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="identifier-set">
    <sch:rule context="/fti004:FTI004UploadIdentifierRequest/fti004:EFTIIDInformation/ram:UniqueIDSetUniqueIDSet/ram:ParameterIDSetCriteria">
      <sch:assert role="T-DAT-03" test="exists(ram:MainCarriageModeCodeParameterScope)">
        The identifier upload does not contain the mode of transport.
      </sch:assert>
      <sch:assert role="T-DAT-03" test="exists(ram:DangerousGoodsIndicationCodeParameterScope)">
        The identifier upload does not contain the dangerous goods code.
      </sch:assert>
    </sch:rule>
  </sch:pattern>
</sch:schema>
