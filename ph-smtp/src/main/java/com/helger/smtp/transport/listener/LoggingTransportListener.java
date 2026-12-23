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
package com.helger.smtp.transport.listener;

import java.util.Collection;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.lang.clazz.ClassHelper;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.level.IErrorLevel;
import com.helger.diagnostics.log.LogHelper;
import com.helger.smtp.listener.EmailDataTransportEvent;
import com.helger.smtp.listener.IEmailDataTransportListener;
import com.helger.smtp.transport.MailSendDetails;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * An implementation of {@link IEmailDataTransportListener} that logs stuff to a logger.
 *
 * @author Philip Helger
 */
@Immutable
public class LoggingTransportListener implements IEmailDataTransportListener
{
  private static final Logger LOGGER = LoggerFactory.getLogger (LoggingTransportListener.class);

  private final IErrorLevel m_aErrorLevel;

  public LoggingTransportListener ()
  {
    this (EErrorLevel.INFO);
  }

  public LoggingTransportListener (@NonNull final IErrorLevel eErrorLevel)
  {
    m_aErrorLevel = ValueEnforcer.notNull (eErrorLevel, "ErrorLevel");
  }

  @NonNull
  public IErrorLevel getErrorLevel ()
  {
    return m_aErrorLevel;
  }

  @NonNull
  public static String getAddressesString (@Nullable final Collection <? extends MailSendDetails> aAddresses)
  {
    if (aAddresses == null || aAddresses.isEmpty ())
      return "[]";
    final StringBuilder aSB = new StringBuilder ().append ('[');
    for (final MailSendDetails aFailure : aAddresses)
    {
      if (aSB.length () > 1)
        aSB.append (", ");
      aSB.append (aFailure.getAddress ());
      if (!aFailure.isAddressValid ())
        aSB.append (" (").append (aFailure.getErrorMessage ()).append (')');
    }
    return aSB.append (']').toString ();
  }

  @NonNull
  public static String getMessageString (@Nullable final Message aMsg)
  {
    if (aMsg == null)
      return "null";

    if (aMsg instanceof final MimeMessage aMimeMsg)
      try
      {
        return "MIME-Msg " + aMimeMsg.getMessageID ();
      }
      catch (final MessagingException ex)
      {
        return "MIME-Msg " + ex.getClass ().getName () + " - " + ex.getMessage ();
      }

    return ClassHelper.getClassLocalName (aMsg.getClass ());
  }

  @NonNull
  public static String getLogString (@NonNull final EmailDataTransportEvent aEvent)
  {
    return "validSent=" +
           getAddressesString (aEvent.getValidSentAddresses ()) +
           "; validUnsent=" +
           getAddressesString (aEvent.getValidUnsentAddresses ()) +
           "; invalid=" +
           getAddressesString (aEvent.getInvalidAddresses ()) +
           "; msg=" +
           getMessageString (aEvent.getMimeMessage ());
  }

  public void messageDelivered (@NonNull final EmailDataTransportEvent aEvent)
  {
    LogHelper.log (LOGGER, m_aErrorLevel, "Message delivered: " + getLogString (aEvent));
  }

  public void messageNotDelivered (@NonNull final EmailDataTransportEvent aEvent)
  {
    LogHelper.log (LOGGER, m_aErrorLevel, "Message not delivered: " + getLogString (aEvent));
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("ErrorLevel", m_aErrorLevel).getToString ();
  }
}
