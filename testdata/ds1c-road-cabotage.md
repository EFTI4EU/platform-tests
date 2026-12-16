# Test data set DS1C (road cabotage)

## About this data set

A Polish carrier performs a domestic carriage within Germany: a cabotage operation. The data set holds the subsets EU01 and EU03, mode of transport road, no dangerous goods. The truck pulls two trailers (transport equipment) registered in different countries, so that values mixed up between them show up. The platform sets the carrier acceptance date at the carrier signature (if your platform can't, enter any date). It also sets the statement code of the consignor signature (eFTI65), so this value is not listed below and not compared. The steps common to all data sets are in [README.md](README.md).

## Values

| Data element | Value |
|---|---|
| Carrier - name (eFTI87) | `TST Synthetic Carrier Sp. z o.o.` |
| Carrier - additional street | `Hala B` |
| Carrier - building number | `12` |
| Carrier - city | `Poznan` |
| Carrier - country code | `PL` |
| Carrier - region | `Wielkopolskie` |
| Carrier - PO box | `PO 101` |
| Carrier - postcode | `61-001` |
| Carrier - street | `ul. Testowa` |
| Carrier acceptance location - additional street | `Gate 3` |
| Carrier acceptance location - building number | `7` |
| Carrier acceptance location - city | `Leipzig` |
| Carrier acceptance location - country code | `DE` |
| Carrier acceptance location - region | `Sachsen` |
| Carrier acceptance location - postcode | `04109` |
| Carrier acceptance location - street | `Musterstrasse` |
| Consignee - name (eFTI68) | `TST Synthetic Consignee Handel GmbH` |
| Consignee - additional street | `Halle 2` |
| Consignee - building number | `42` |
| Consignee - city | `München` |
| Consignee - country code | `DE` |
| Consignee - region | `Bayern` |
| Consignee - PO box | `PF 2042` |
| Consignee - postcode | `80331` |
| Consignee - street | `Beispielweg` |
| Consignee receipt location - additional street | `Rampe 5` |
| Consignee receipt location - building number | `42` |
| Consignee receipt location - city | `München` |
| Consignee receipt location - country code | `DE` |
| Consignee receipt location - region | `Bayern` |
| Consignee receipt location - postcode | `80331` |
| Consignee receipt location - street | `Beispielweg` |
| Consignor - name (35 characters, maximum length) | `TST Synthetic Consignor & Söhne OHG` |
| Consignor - additional street | `Gate 3` |
| Consignor - building number | `7` |
| Consignor - city | `Leipzig` |
| Consignor - country code | `DE` |
| Consignor - region | `Sachsen` |
| Consignor - department | `Shipping department` |
| Consignor - PO box | `PF 1007` |
| Consignor - postcode | `04109` |
| Consignor - street | `Musterstrasse` |
| Gross weight of the consignment (eFTI41) | `12500 KGM` |
| Dangerous goods on board | no (ri-v0.5: `false`; xm-v1.0-beta: not part of the data set, the identifier upload carries code `2`) |
| Mode of transport (eFTI581) | `3` (road) |
| Transport means - registration plate (eFTI618) | `BAB132` (deliberate typo), corrected to `BAB123`; scheme agency `ZZZ` (mutually defined) |
| Transport means - registration country (eFTI620) | `PL` |
| Transport means - type code (eFTI617) | `3100` (truck, tautliner with removal trailer) |
| Goods description (eFTI699) | `Machine parts on 24 euro pallets: steel flanges, gaskets and ball bearings, packed in cardboard boxes, stretch-wrapped. Free-text element filled to its maximum length of 512 characters for the round-trip test, padded with digits: 012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901` (language `en`) |
| Packages - quantity (eFTI685) | `24` |
| Packages - marking text (eFTI691) | `TST-MARK-0024` (language `en`) |
| Packages - type code (eFTI688) | `PX` (pallet) |
| First trailer - category code (eFTI378) | `TE` (trailer) |
| First trailer - identifier (eFTI374) | `PO4711T` (scheme agency `502`, UIRR) |
| First trailer - registration country (eFTI578) | `PL` |
| First trailer - sequence number (eFTI987) | `1` |
| Second trailer - category code (eFTI378) | `TE` (trailer) |
| Second trailer - identifier (eFTI374) | `LTC4712T` (scheme agency `502`, UIRR) |
| Second trailer - registration country (eFTI578) | `DE` |
| Second trailer - sequence number (eFTI987) | `2` |
