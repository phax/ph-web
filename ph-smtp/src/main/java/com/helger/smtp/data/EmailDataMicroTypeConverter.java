/*
 * Copyright (C) 2014-2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.smtp.data;

import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.Map;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.misc.ContainsSoftMigration;
import com.helger.base.email.EmailAddress;
import com.helger.base.email.IEmailAddress;
import com.helger.datetime.web.PDTWebDateHelper;
import com.helger.xml.microdom.IMicroElement;
import com.helger.xml.microdom.MicroElement;
import com.helger.xml.microdom.convert.IMicroTypeConverter;
import com.helger.xml.microdom.convert.MicroTypeConverter;
import com.helger.xml.microdom.util.MicroHelper;

/**
 * Micro type converter for class {@link EmailData}.
 *
 * @author Philip Helger
 */
@Immutable
public final class EmailDataMicroTypeConverter implements IMicroTypeConverter <EmailData>
{
  private static final String ATTR_TYPE = "type";
  private static final String ATTR_ADDRESS = "address";
  private static final String ATTR_PERSONAL = "personal";
  private static final String ELEMENT_FROM = "from";
  private static final String ELEMENT_REPLYTO = "replyto";
  private static final String ELEMENT_TO = "to";
  private static final String ELEMENT_CC = "cc";
  private static final String ELEMENT_BCC = "bcc";
  private static final String ATTR_SENTDATETIME = "sentdatetime";
  private static final String ATTR_SUBJECT = "subject";
  private static final String ELEMENT_BODY = "body";
  private static final String ELEMENT_ATTACHMENTS = "attachments";
  private static final String ELEMENT_CUSTOM = "custom";
  private static final String ATTR_ID = "id";

  private static void _writeEmailAddress (@NonNull final IMicroElement eParent,
                                          @NonNull final IEmailAddress aEmailAddress)
  {
    eParent.setAttribute (ATTR_ADDRESS, aEmailAddress.getAddress ());
    if (aEmailAddress.getPersonal () != null)
      eParent.setAttribute (ATTR_PERSONAL, aEmailAddress.getPersonal ());
  }

  @NonNull
  public IMicroElement convertToMicroElement (@NonNull final EmailData aEmailData,
                                              @Nullable final String sNamespaceURI,
                                              @NonNull final String sTagName)
  {
    final IMicroElement eEmailData = new MicroElement (sNamespaceURI, sTagName);
    eEmailData.setAttribute (ATTR_TYPE, aEmailData.getEmailType ().getID ());

    if (aEmailData.getFrom () != null)
      _writeEmailAddress (eEmailData.addElementNS (sNamespaceURI, ELEMENT_FROM), aEmailData.getFrom ());
    for (final IEmailAddress aReplyTo : aEmailData.replyTo ())
      _writeEmailAddress (eEmailData.addElementNS (sNamespaceURI, ELEMENT_REPLYTO), aReplyTo);
    for (final IEmailAddress aTo : aEmailData.to ())
      _writeEmailAddress (eEmailData.addElementNS (sNamespaceURI, ELEMENT_TO), aTo);
    for (final IEmailAddress aCc : aEmailData.cc ())
      _writeEmailAddress (eEmailData.addElementNS (sNamespaceURI, ELEMENT_CC), aCc);
    for (final IEmailAddress aBcc : aEmailData.bcc ())
      _writeEmailAddress (eEmailData.addElementNS (sNamespaceURI, ELEMENT_BCC), aBcc);

    if (aEmailData.getSentDateTime () != null)
      eEmailData.setAttributeWithConversion (ATTR_SENTDATETIME, aEmailData.getSentDateTime ());

    if (aEmailData.getSubject () != null)
      eEmailData.setAttribute (ATTR_SUBJECT, aEmailData.getSubject ());

    if (aEmailData.getBody () != null)
      eEmailData.addElementNS (sNamespaceURI, ELEMENT_BODY).addText (aEmailData.getBody ());

    eEmailData.addChild (MicroTypeConverter.convertToMicroElement (aEmailData.getAttachments (),
                                                                   sNamespaceURI,
                                                                   ELEMENT_ATTACHMENTS));

    for (final Map.Entry <String, String> aEntry : aEmailData.attrs ()
                                                             .getSortedByKey (Comparator.naturalOrder ())
                                                             .entrySet ())
    {
      final IMicroElement eCustom = eEmailData.addElementNS (sNamespaceURI, ELEMENT_CUSTOM);
      eCustom.setAttribute (ATTR_ID, aEntry.getKey ());
      eCustom.addText (aEntry.getValue ());
    }

    return eEmailData;
  }

  @NonNull
  private static IEmailAddress _readEmailAddress (@NonNull final IMicroElement eElement)
  {
    final String sAddress = eElement.getAttributeValue (ATTR_ADDRESS);
    final String sPersonal = eElement.getAttributeValue (ATTR_PERSONAL);
    return new EmailAddress (sAddress, sPersonal);
  }

  @NonNull
  @ContainsSoftMigration
  public EmailData convertToNative (@NonNull final IMicroElement eEmailData)
  {
    final String sEmailType = eEmailData.getAttributeValue (ATTR_TYPE);
    final EEmailType eEmailType = EEmailType.getFromIDOrNull (sEmailType);
    final EmailData aEmailData = new EmailData (eEmailType);

    final IMicroElement eFrom = eEmailData.getFirstChildElement (ELEMENT_FROM);
    if (eFrom != null)
      aEmailData.setFrom (_readEmailAddress (eFrom));

    for (final IMicroElement eReplyTo : eEmailData.getAllChildElements (ELEMENT_REPLYTO))
      aEmailData.replyTo ().add (_readEmailAddress (eReplyTo));

    for (final IMicroElement eTo : eEmailData.getAllChildElements (ELEMENT_TO))
      aEmailData.to ().add (_readEmailAddress (eTo));

    for (final IMicroElement eCc : eEmailData.getAllChildElements (ELEMENT_CC))
      aEmailData.cc ().add (_readEmailAddress (eCc));

    for (final IMicroElement eBcc : eEmailData.getAllChildElements (ELEMENT_BCC))
      aEmailData.bcc ().add (_readEmailAddress (eBcc));

    final LocalDateTime aSentDateTime = eEmailData.getAttributeValueWithConversion (ATTR_SENTDATETIME,
                                                                                    LocalDateTime.class);
    if (aSentDateTime != null)
      aEmailData.setSentDateTime (aSentDateTime);
    else
    {
      // Soft migration
      final String sSentDate = eEmailData.getAttributeValue ("sentdate");
      if (sSentDate != null)
      {
        final ZonedDateTime aDT = PDTWebDateHelper.getZonedDateTimeFromXSD (sSentDate);
        if (aDT != null)
          aEmailData.setSentDateTime (aDT.toLocalDateTime ());
      }
    }

    aEmailData.setSubject (eEmailData.getAttributeValue (ATTR_SUBJECT));
    aEmailData.setBody (MicroHelper.getChildTextContent (eEmailData, ELEMENT_BODY));

    final IMicroElement eAttachments = eEmailData.getFirstChildElement (ELEMENT_ATTACHMENTS);
    if (eAttachments != null)
    {
      // Default way: use converter
      aEmailData.setAttachments (MicroTypeConverter.convertToNative (eAttachments, EmailAttachmentList.class));
    }
    else
    {
      // For legacy stuff:
      final EmailAttachmentList aAttachments = new EmailAttachmentList ();
      for (final IMicroElement eAttachment : eEmailData.getAllChildElements ("attachment"))
        aAttachments.addAttachment (MicroTypeConverter.convertToNative (eAttachment, EmailAttachment.class));
      if (!aAttachments.isEmpty ())
        aEmailData.setAttachments (aAttachments);
    }

    for (final IMicroElement eCustom : eEmailData.getAllChildElements (ELEMENT_CUSTOM))
      aEmailData.attrs ().putIn (eCustom.getAttributeValue (ATTR_ID), eCustom.getTextContent ());

    return aEmailData;
  }
}
