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
package com.helger.useragent.spider;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.equals.EqualsHelper;
import com.helger.base.hashcode.HashCodeGenerator;
import com.helger.base.id.IHasID;
import com.helger.base.tostring.ToStringGenerator;

/**
 * Contains information about a single web spider.
 *
 * @author Philip Helger
 */
@NotThreadSafe
public class WebSpiderInfo implements IHasID <String>
{
  private final String m_sID;
  private String m_sName;
  private EWebSpiderType m_eType;
  private String m_sInfo;

  public WebSpiderInfo (@NonNull @Nonempty final String sID)
  {
    m_sID = ValueEnforcer.notEmpty (sID, "ID");
  }

  @NonNull
  public final String getID ()
  {
    return m_sID;
  }

  @Nullable
  public final String getName ()
  {
    return m_sName;
  }

  @NonNull
  final WebSpiderInfo setName (@Nullable final String sName)
  {
    m_sName = sName;
    return this;
  }

  @Nullable
  public final EWebSpiderType getType ()
  {
    return m_eType;
  }

  @NonNull
  final WebSpiderInfo setType (@Nullable final EWebSpiderType eType)
  {
    m_eType = eType;
    return this;
  }

  @Nullable
  public final String getInfo ()
  {
    return m_sInfo;
  }

  @NonNull
  final WebSpiderInfo setInfo (@Nullable final String sInfo)
  {
    m_sInfo = sInfo;
    return this;
  }

  @Override
  public boolean equals (final Object o)
  {
    if (o == this)
      return true;
    if (o == null || !getClass ().equals (o.getClass ()))
      return false;
    final WebSpiderInfo rhs = (WebSpiderInfo) o;
    return m_sID.equals (rhs.m_sID) &&
           EqualsHelper.equals (m_sName, rhs.m_sName) &&
           EqualsHelper.equals (m_eType, rhs.m_eType) &&
           EqualsHelper.equals (m_sInfo, rhs.m_sInfo);
  }

  @Override
  public int hashCode ()
  {
    return new HashCodeGenerator (this).append (m_sID)
                                       .append (m_sName)
                                       .append (m_eType)
                                       .append (m_sInfo)
                                       .getHashCode ();
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("id", m_sID)
                                       .appendIfNotNull ("name", m_sName)
                                       .appendIfNotNull ("type", m_eType)
                                       .appendIfNotNull ("info", m_sInfo)
                                       .getToString ();
  }
}
