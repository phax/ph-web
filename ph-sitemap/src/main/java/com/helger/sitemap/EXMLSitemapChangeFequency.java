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
package com.helger.sitemap;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.base.id.IHasID;
import com.helger.base.lang.EnumHelper;
import com.helger.base.string.StringHelper;

/**
 * The determined change frequency of a sitemap entry
 *
 * @author Philip Helger
 */
public enum EXMLSitemapChangeFequency implements IHasID <String>
{
  ALWAYS ("always"),
  HOURLY ("hourly"),
  DAILY ("daily"),
  WEEKLY ("weekly"),
  MONTHLY ("monthly"),
  YEARLY ("yearly"),
  NEVER ("never");

  private final String m_sText;

  EXMLSitemapChangeFequency (@NonNull @Nonempty final String sText)
  {
    m_sText = sText;
  }

  @NonNull
  @Nonempty
  public String getText ()
  {
    return m_sText;
  }

  /**
   * @return The ID of the change frequency. Identical to {@link #getText()}.
   * @since 11.6.0
   */
  @NonNull
  @Nonempty
  public String getID ()
  {
    return m_sText;
  }

  @Nullable
  public static EXMLSitemapChangeFequency getFromTextOrNull (@Nullable final String sText)
  {
    if (StringHelper.isEmpty (sText))
      return null;

    return EnumHelper.findFirst (EXMLSitemapChangeFequency.class, x -> x.m_sText.equals (sText));
  }

  /**
   * @param sID
   *        The ID to search. May be <code>null</code>.
   * @return <code>null</code> if no such change frequency exists.
   * @since 11.6.0
   */
  @Nullable
  public static EXMLSitemapChangeFequency getFromIDOrNull (@Nullable final String sID)
  {
    return EnumHelper.getFromIDOrNull (EXMLSitemapChangeFequency.class, sID);
  }
}
