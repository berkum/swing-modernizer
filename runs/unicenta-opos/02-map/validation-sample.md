# Échantillon de validation — unicenta-opos

Méthodes tirées au hasard, de façon reproductible, dans chaque catégorie. Lire le code de chacune, puis noter :
- si la catégorie est juste ;
- pour une règle, si son degré d'enchevêtrement et sa description sont justes.

| # | Catégorie | Méthode | Emplacement | Règle | Catégorie juste ? | Enchevêtrement juste ? | Description utile ? | Remarque |
|---:|---|---|---|---|---|---|---|---|
| 1 | domaine | `com.unicenta.pos.payment.JPaymentSelect$JPaymentMagcardCreator#getIconKey()` | unicenta-opos/src/main/java/com/unicenta/pos/payment/JPaymentSelect.java:298-299 |  |  |  |  |  |
| 2 | domaine | `com.unicenta.data.loader.BatchSentence$ExceptionsResultSet#getObject(int)` | unicenta-opos/src/main/java/com/unicenta/data/loader/BatchSentence.java:164-166 | data-access-0025 |  |  |  |  |
| 3 | domaine | `com.unicenta.pos.payment.PaymentInfoMagcard#setVerification(java.lang.String)` | unicenta-opos/src/main/java/com/unicenta/pos/payment/PaymentInfoMagcard.java:295-297 |  |  |  |  |  |
| 4 | domaine | `com.unicenta.pos.forms.DataLogicSales#setVoucherPending()` | unicenta-opos/src/main/java/com/unicenta/pos/forms/DataLogicSales.java:2586-2591 | other-0065 |  |  |  |  |
| 5 | domaine | `com.unicenta.pos.forms.DataLogicSales#getProductsList()` | unicenta-opos/src/main/java/com/unicenta/pos/forms/DataLogicSales.java:787-824 |  |  |  |  |  |
| 6 | domaine | `com.unicenta.pos.suppliers.DataLogicSuppliers$1#writeValues()` | unicenta-opos/src/main/java/com/unicenta/pos/suppliers/DataLogicSuppliers.java:201-204 |  |  |  |  |  |
| 7 | domaine | `com.unicenta.pos.ticket.TicketLineInfo1#isProductWarranty()` | unicenta-opos/src/main/java/com/unicenta/pos/ticket/TicketLineInfo1.java:632-636 |  |  |  |  |  |
| 8 | domaine | `com.unicenta.data.loader.PreparedSentence$PreparedSentencePars#setTimestamp(int,java.util.Date)` | unicenta-opos/src/main/java/com/unicenta/data/loader/PreparedSentence.java:134-140 | data-access-0074 |  |  |  |  |
| 9 | domaine | `com.unicenta.pos.payment.VoucherPaymentInfo#getCardName()` | unicenta-opos/src/main/java/com/unicenta/pos/payment/VoucherPaymentInfo.java:109-111 |  |  |  |  |  |
| 10 | domaine | `com.unicenta.pos.ticket.TicketInfo#getActiveCash()` | unicenta-opos/src/main/java/com/unicenta/pos/ticket/TicketInfo.java:337-339 |  |  |  |  |  |
| 11 | déplaçable | `com.unicenta.pos.sales.shared.JTicketsReprintList#printTicket(java.lang.String,com.unicenta.pos.ticket.TicketInfo,java.lang.Object)` | unicenta-opos/src/main/java/com/unicenta/pos/sales/shared/JTicketsReprintList.java:296-338 | sales-0112 |  |  |  |  |
| 12 | déplaçable | `com.unicenta.pos.imports.JPanelCSVCleardb#activate()` | unicenta-opos/src/main/java/com/unicenta/pos/imports/JPanelCSVCleardb.java:90-107 | other-0092 |  |  |  |  |
| 13 | déplaçable | `com.unicenta.pos.sales.JPanelTicket#warrantyCheck(com.unicenta.pos.ticket.TicketInfo)` | unicenta-opos/src/main/java/com/unicenta/pos/sales/JPanelTicket.java:1898-1909 | sales-0043 |  |  |  |  |
| 14 | déplaçable | `com.unicenta.pos.transfer.Transfer#clearData()` | unicenta-opos/src/main/java/com/unicenta/pos/transfer/Transfer.java:416-475 | other-0125 |  |  |  |  |
| 15 | déplaçable | `com.unicenta.pos.imports.StockQtyImport#deleteStockCurrent(java.lang.String,java.lang.String,java.lang.Double)` | unicenta-opos/src/main/java/com/unicenta/pos/imports/StockQtyImport.java:462-484 | other-0099 |  |  |  |  |
| 16 | délégation | `com.unicenta.pos.printer.screen.DeviceDisplayPanel#repaintLines()` | unicenta-opos/src/main/java/com/unicenta/pos/printer/screen/DeviceDisplayPanel.java:127-130 |  |  |  |  |  |
| 17 | délégation | `com.unicenta.pos.sales.restaurant.JTicketsBagRestaurantMap#moveTicket()` | unicenta-opos/src/main/java/com/unicenta/pos/sales/restaurant/JTicketsBagRestaurantMap.java:356-373 |  |  |  |  |  |
| 18 | délégation | `com.unicenta.pos.inventory.StockDiaryEditor#m_jbtndateActionPerformed(java.awt.event.ActionEvent)` | unicenta-opos/src/main/java/com/unicenta/pos/inventory/StockDiaryEditor.java:910-923 |  |  |  |  |  |
| 19 | délégation | `com.unicenta.pos.suppliers.SuppliersView#jBtnShowTransActionPerformed(java.awt.event.ActionEvent)` | unicenta-opos/src/main/java/com/unicenta/pos/suppliers/SuppliersView.java:1249-1266 |  |  |  |  |  |
| 20 | délégation | `com.unicenta.pos.imports.CustomerCSVImport#updateRecord(java.lang.String)` | unicenta-opos/src/main/java/com/unicenta/pos/imports/CustomerCSVImport.java:442-447 |  |  |  |  |  |
| 21 | interface | `com.unicenta.data.user.BrowsableEditableData#removeBrowseListener(com.unicenta.data.user.BrowseListener)` | unicenta-opos/src/main/java/com/unicenta/data/user/BrowsableEditableData.java:193-195 |  |  |  |  |  |
| 22 | interface | `com.unicenta.data.user.BrowsableEditableData#loadData()` | unicenta-opos/src/main/java/com/unicenta/data/user/BrowsableEditableData.java:310-315 |  |  |  |  |  |
| 23 | interface | `com.unicenta.pos.sales.restaurant.JCalendarItemRenderer#firePropertyChange(java.lang.String,boolean,boolean)` | unicenta-opos/src/main/java/com/unicenta/pos/sales/restaurant/JCalendarItemRenderer.java:135-135 |  |  |  |  |  |
| 24 | interface | `com.unicenta.pos.suppliers.SuppliersView#resetTranxTable()` | unicenta-opos/src/main/java/com/unicenta/pos/suppliers/SuppliersView.java:388-407 |  |  |  |  |  |
| 25 | interface | `com.unicenta.pos.forms.JPrincipalApp#exitToLogin()` | unicenta-opos/src/main/java/com/unicenta/pos/forms/JPrincipalApp.java:402-404 |  |  |  |  |  |
| 26 | mêlée | `com.unicenta.pos.inventory.AttributeValuesPanel#init()` | unicenta-opos/src/main/java/com/unicenta/pos/inventory/AttributeValuesPanel.java:46-69 | inventory-0006 |  |  |  |  |
| 27 | mêlée | `com.unicenta.pos.sales.JPanelTicket#refreshTicket()` | unicenta-opos/src/main/java/com/unicenta/pos/sales/JPanelTicket.java:574-633 | sales-0036 |  |  |  |  |
| 28 | mêlée | `com.unicenta.pos.config.JPanelConfigDatabase#jbtnCreateDBActionPerformed(java.awt.event.ActionEvent)` | unicenta-opos/src/main/java/com/unicenta/pos/config/JPanelConfigDatabase.java:1167-1219 | other-0030 |  |  |  |  |
| 29 | mêlée | `com.unicenta.pos.transfer.Transfer#jbtnSetActionPerformed(java.awt.event.ActionEvent)` | unicenta-opos/src/main/java/com/unicenta/pos/transfer/Transfer.java:2869-2966 | other-0130 |  |  |  |  |
| 30 | mêlée | `com.unicenta.pos.printer.TicketParser#endElement(java.lang.String,java.lang.String,java.lang.String)` | unicenta-opos/src/main/java/com/unicenta/pos/printer/TicketParser.java:329-449 | devices-0015 |  |  |  |  |
| 31 | mêlée | `com.unicenta.pos.panels.JPanelCloseMoney#loadData()` | unicenta-opos/src/main/java/com/unicenta/pos/panels/JPanelCloseMoney.java:171-287 | other-0102 |  |  |  |  |
| 32 | mêlée | `com.unicenta.pos.sales.JPanelTicket#setActiveTicket(com.unicenta.pos.ticket.TicketInfo,java.lang.Object)` | unicenta-opos/src/main/java/com/unicenta/pos/sales/JPanelTicket.java:501-564 | sales-0040 |  |  |  |  |
| 33 | mêlée | `com.unicenta.pos.printer.javapos.DevicePrinterJavaPOS#printImage(java.awt.image.BufferedImage)` | unicenta-opos/src/main/java/com/unicenta/pos/printer/javapos/DevicePrinterJavaPOS.java:141-155 | devices-0039 |  |  |  |  |
| 34 | mêlée | `com.unicenta.pos.payment.JPaymentSelect#printState()` | unicenta-opos/src/main/java/com/unicenta/pos/payment/JPaymentSelect.java:456-466 | payment-0004 |  |  |  |  |
| 35 | mêlée | `com.unicenta.pos.config.JPanelConfigDatabase#dbConnectButtonActionPerformed(java.awt.event.ActionEvent)` | unicenta-opos/src/main/java/com/unicenta/pos/config/JPanelConfigDatabase.java:975-1038 | other-0026 |  |  |  |  |
