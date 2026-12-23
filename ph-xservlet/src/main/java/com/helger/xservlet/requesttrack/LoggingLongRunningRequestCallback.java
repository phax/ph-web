/*
 * Copyright (C) 2016-2026 Philip Helger (www.helger.com)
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
package com.helger.xservlet.requesttrack;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.log.LogEscapeHelper;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.level.IErrorLevel;
import com.helger.diagnostics.log.LogHelper;
import com.helger.web.scope.IRequestWebScope;

/**
 * A simple implementation of {@link ILongRunningRequestCallback} simply logging such events.
 *
 * @author Philip Helger
 * @since 9.0.0
 */
@NotThreadSafe
public class LoggingLongRunningRequestCallback implements ILongRunningRequestCallback
{
  public static final boolean DEFAULT_LOG_REMOTE_ADDR = true;
  private static final Logger LOGGER = LoggerFactory.getLogger (LoggingLongRunningRequestCallback.class);

  private IErrorLevel m_aErrorLevel;
  private boolean m_bLogRemoteAddr = DEFAULT_LOG_REMOTE_ADDR;

  public LoggingLongRunningRequestCallback ()
  {
    this (EErrorLevel.WARN);
  }

  public LoggingLongRunningRequestCallback (@NonNull final IErrorLevel aErrorLevel)
  {
    setErrorLevel (aErrorLevel);
  }

  /**
   * @return The error level as provided in the constructor. Never <code>null</code>.
   */
  @NonNull
  public final IErrorLevel getErrorLevel ()
  {
    return m_aErrorLevel;
  }

  @NonNull
  public final LoggingLongRunningRequestCallback setErrorLevel (@NonNull final IErrorLevel aErrorLevel)
  {
    m_aErrorLevel = ValueEnforcer.notNull (aErrorLevel, "ErrorLevel");
    return this;
  }

  public final boolean isLogRemoteAddr ()
  {
    return m_bLogRemoteAddr;
  }

  @NonNull
  public final LoggingLongRunningRequestCallback setLogRemoteAddr (final boolean bLogRemoteAddr)
  {
    m_bLogRemoteAddr = bLogRemoteAddr;
    return this;
  }

  public void onLongRunningRequest (@NonNull @Nonempty final String sUniqueRequestID,
                                    @NonNull final IRequestWebScope aRequestScope,
                                    @Nonnegative final long nRunningMilliseconds)
  {
    LogHelper.log (LOGGER,
                   m_aErrorLevel,
                   () -> "Long running request. ID=" +
                         sUniqueRequestID +
                         "; millisecs=" +
                         nRunningMilliseconds +
                         (m_bLogRemoteAddr ? "; Remote IP=" + aRequestScope.getRemoteAddr () : "") +
                         "; URL=" +
                         LogEscapeHelper.getEscaped (aRequestScope.getURLEncoded ()));
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("ErrorLevel", m_aErrorLevel)
                                       .append ("LogRemoteAddr", m_bLogRemoteAddr)
                                       .getToString ();
  }
}
