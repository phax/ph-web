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
package com.helger.useragent.uaprofile;

import java.util.Locale;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.function.Consumer;
import java.util.regex.Matcher;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.GuardedBy;
import com.helger.annotation.concurrent.ThreadSafe;
import com.helger.annotation.style.PresentForCodeCoverage;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.CGlobal;
import com.helger.base.codec.base64.Base64;
import com.helger.base.concurrent.SimpleReadWriteLock;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.log.LogEscapeHelper;
import com.helger.base.string.StringHelper;
import com.helger.base.string.StringParser;
import com.helger.base.url.URLHelper;
import com.helger.cache.regex.RegExHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.ICommonsCollection;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsSet;
import com.helger.collection.map.LRUSet;
import com.helger.http.CHttpHeader;

/**
 * Central cache for known UAProfiles.
 *
 * @author Philip Helger
 */
@ThreadSafe
public final class UAProfileDatabase
{
  public static final int EXPECTED_MD5_DIGEST_LENGTH = 16;

  /**
   * The maximum number of unique UA profiles that are remembered. If the limit is reached, the
   * eldest entry is removed when a new UA profile is added. A removed UA profile that is received
   * again is considered new and the callback is invoked again.
   *
   * @since 11.5.0
   */
  public static final int MAX_UNIQUE_UA_PROFILES = 10_000;

  private static final Logger LOGGER = LoggerFactory.getLogger (UAProfileDatabase.class);

  private static final SimpleReadWriteLock RW_LOCK = new SimpleReadWriteLock ();
  @GuardedBy ("RW_LOCK")
  private static final LRUSet <UAProfile> UNIQUE_UA_PROFILES = new LRUSet <> (MAX_UNIQUE_UA_PROFILES);
  @GuardedBy ("RW_LOCK")
  private static Consumer <? super UAProfile> s_aNewUAProfileCallback;

  @PresentForCodeCoverage
  private static final UAProfileDatabase INSTANCE = new UAProfileDatabase ();

  private UAProfileDatabase ()
  {}

  @Nullable
  public static Consumer <? super UAProfile> getNewUAProfileCallback ()
  {
    return RW_LOCK.readLockedGet (() -> s_aNewUAProfileCallback);
  }

  public static void setNewUAProfileCallback (@Nullable final Consumer <? super UAProfile> aCallback)
  {
    RW_LOCK.writeLocked (() -> s_aNewUAProfileCallback = aCallback);
  }

  @Nullable
  private static String _getExtendedNamespaceValue (@NonNull final String sOpt)
  {
    final Matcher aMatcher = RegExHelper.getMatcher (".+ns=(\\d+).*", sOpt);
    return aMatcher.matches () ? aMatcher.group (1) : null;
  }

  @NonNull
  private static String _getUnifiedHeaderName (@NonNull final String sHeaderName)
  {
    return sHeaderName.toLowerCase (Locale.US);
  }

  @Nullable
  private static String _getCleanedUp (@Nullable final String sText)
  {
    if (StringHelper.isEmpty (sText))
      return sText;

    // trim string
    String sValue = sText.trim ();

    // Cut surrounding quotes (if any)
    if (StringHelper.getFirstChar (sValue) == '"')
      sValue = sValue.substring (1);
    if (StringHelper.getLastChar (sValue) == '"')
      sValue = sValue.substring (0, sValue.length () - 1);
    return sValue;
  }

  @NonNull
  private static ICommonsMap <Integer, String> _getProfileDiffData (@NonNull final IUAProfileHeaderProvider aHeaderProvider,
                                                                    final String sExtNSValue)
  {
    // Determine the profile diffs to use
    ICommonsCollection <String> aProfileDiffs = aHeaderProvider.getHeaders (CHttpHeader.X_WAP_PROFILE_DIFF);
    if (aProfileDiffs.isEmpty ())
    {
      aProfileDiffs = aHeaderProvider.getHeaders (CHttpHeader.PROFILE_DIFF);
      if (aProfileDiffs.isEmpty ())
        aProfileDiffs = aHeaderProvider.getHeaders (CHttpHeader.WAP_PROFILE_DIFF);
    }
    // Parse the diffs
    final ICommonsMap <Integer, String> aProfileDiffData = new CommonsHashMap <> ();
    for (String sProfileDiff : aProfileDiffs)
    {
      sProfileDiff = sProfileDiff.trim ();

      // Find the profile diff index (e.g. '1;<?xml....')
      final int nSemicolonIndex = sProfileDiff.indexOf (';');
      if (nSemicolonIndex == -1)
      {
        LOGGER.warn ("Failed to find ';' in profile diff header value '" +
                     LogEscapeHelper.getEscaped (sProfileDiff) +
                     "'!");
        continue;
      }
      final String sProfileDiffIndex = sProfileDiff.substring (0, nSemicolonIndex);
      final int nIndex = StringParser.parseInt (sProfileDiffIndex, CGlobal.ILLEGAL_UINT);
      if (nIndex == CGlobal.ILLEGAL_UINT)
      {
        LOGGER.warn ("Failed to convert UAProf difference index '" +
                     LogEscapeHelper.getEscaped (sProfileDiffIndex) +
                     "' to a number!");
        continue;
      }
      // Cut the leading number
      sProfileDiff = sProfileDiff.substring (nSemicolonIndex + 1).trim ();
      aProfileDiffData.put (Integer.valueOf (nIndex), sProfileDiff);
    }
    if (aProfileDiffData.isEmpty () && sExtNSValue != null)
    {
      // Scan for CCPP profile diff data
      final String sPrefix = _getUnifiedHeaderName (sExtNSValue + "-Profile-Diff-");

      // Extract all matching headers, in case non-consecutive numbers are used
      for (String sHeaderName : aHeaderProvider.getAllHeaderNames ())
      {
        sHeaderName = _getUnifiedHeaderName (sHeaderName);
        if (sHeaderName.startsWith (sPrefix))
        {
          // We found a matching profile-diff header (e.g. "80-Profile-Diff-1")
          final int nIndex = StringParser.parseInt (sHeaderName.substring (sPrefix.length ()), CGlobal.ILLEGAL_UINT);
          if (nIndex != CGlobal.ILLEGAL_UINT)
          {
            // Handle profile diff
            String sProfileDiff = aHeaderProvider.getHeaderValue (sHeaderName);
            sProfileDiff = _getCleanedUp (sProfileDiff);
            aProfileDiffData.put (Integer.valueOf (nIndex), sProfileDiff);
          }
          else
          {
            LOGGER.warn ("Failed to extract numerical number from header name '" +
                         LogEscapeHelper.getEscaped (sHeaderName) +
                         "'");
          }
        }
      }
    }
    return aProfileDiffData;
  }

  @Nullable
  public static UAProfile getUAProfileFromRequest (@NonNull final IUAProfileHeaderProvider aHeaderProvider)
  {
    ValueEnforcer.notNull (aHeaderProvider, "HeaderProvider");

    // Determine the main profile to use
    String sExtNSValue = null;
    ICommonsCollection <String> aProfiles = aHeaderProvider.getHeaders (CHttpHeader.X_WAP_PROFILE);
    if (aProfiles.isEmpty ())
    {
      aProfiles = aHeaderProvider.getHeaders (CHttpHeader.PROFILE);
      if (aProfiles.isEmpty ())
      {
        aProfiles = aHeaderProvider.getHeaders (CHttpHeader.WAP_PROFILE);
        if (aProfiles.isEmpty ())
        {
          // Check CCPP headers
          String sExt = aHeaderProvider.getHeaderValue (CHttpHeader.OPT);
          if (sExt == null)
            sExt = aHeaderProvider.getHeaderValue (CHttpHeader.MAN);
          if (sExt != null)
          {
            sExtNSValue = _getExtendedNamespaceValue (sExt);
            if (sExtNSValue != null)
            {
              aProfiles = aHeaderProvider.getHeaders (sExtNSValue + "-Profile");
              if (aProfiles.isEmpty ())
                LOGGER.warn ("Found CCPP header namespace '" +
                             LogEscapeHelper.getEscaped (sExtNSValue) +
                             "' but found no profile header!");
            }
            else
            {
              LOGGER.warn ("Failed to extract namespace value from CCPP header '" + LogEscapeHelper.getEscaped (sExt) + "'");
            }
          }
        }
      }
    }
    // Parse profile headers
    final ICommonsList <String> aProfileData = new CommonsArrayList <> ();
    final ICommonsMap <Integer, byte []> aProfileDiffDigests = new CommonsHashMap <> ();
    for (String sProfile : aProfiles)
    {
      sProfile = _getCleanedUp (sProfile);
      if (StringHelper.isNotEmpty (sProfile))
      {
        // Start tokenizing. Example (with stripped leading and trailing
        // quotes):
        // http://www.ex.com/hw," "1-CWccARHXxtYJE+rKkoD8ng==
        final StringTokenizer aTokenizer = new StringTokenizer (sProfile, "\",");
        while (aTokenizer.hasMoreTokens ())
        {
          final String sToken = aTokenizer.nextToken ().trim ();
          if (StringHelper.isNotEmpty (sToken))
          {
            final Matcher aMatcher = RegExHelper.getMatcher ("^(\\d+)-(.+)$", sToken);
            if (aMatcher.matches ())
            {
              // It seems to be a profile diff digest
              final String sDiffIndex = aMatcher.group (1);
              final String sDiffDigest = aMatcher.group (2);
              final int nDiffIndex = StringParser.parseInt (sDiffIndex, CGlobal.ILLEGAL_UINT);
              if (nDiffIndex != CGlobal.ILLEGAL_UINT)
              {
                if (StringHelper.isNotEmpty (sDiffDigest))
                {
                  final byte [] aDigest = Base64.safeDecode (sDiffDigest);
                  if (aDigest != null)
                  {
                    // MD5 hashes have 16 bytes!
                    if (aDigest.length == EXPECTED_MD5_DIGEST_LENGTH)
                      aProfileDiffDigests.put (Integer.valueOf (nDiffIndex), aDigest);
                    else
                    {
                      LOGGER.warn ("Decoded Base64 profile diff digest has an illegal length of " + aDigest.length);
                    }
                  }
                  else
                  {
                    LOGGER.warn ("Failed to decode Base64 profile diff digest '" +
                                 LogEscapeHelper.getEscaped (sDiffDigest) +
                                 "' from token '" +
                                 LogEscapeHelper.getEscaped (sToken) +
                                 "'");
                  }
                }
                else
                {
                  LOGGER.warn ("Found no diff digest in token '" + LogEscapeHelper.getEscaped (sToken) + "'");
                }
              }
              else
              {
                LOGGER.warn ("Failed to parse profile diff index from '" + LogEscapeHelper.getEscaped (sToken) + "'");
              }
            }
            else
            {
              // Assume it is a URL
              if (URLHelper.getAsURL (sToken) != null)
                aProfileData.add (sToken);
              else
              {
                LOGGER.error ("Failed to convert profile token '" + LogEscapeHelper.getEscaped (sToken) + "' to a URL!");
              }
            }
          }
        }
      }
    }
    if (aProfileData.isEmpty () && aProfileDiffDigests.isEmpty ())
    {
      // No UAProfile found -> no need to look for differences
      return null;
    }
    // Read diffs
    final ICommonsMap <Integer, String> aProfileDiffData = _getProfileDiffData (aHeaderProvider, sExtNSValue);

    // Merge data and digest
    final ICommonsMap <Integer, UAProfileDiff> aProfileDiffs = new CommonsHashMap <> ();
    for (final Map.Entry <Integer, String> aEntry : aProfileDiffData.entrySet ())
    {
      final Integer aIndex = aEntry.getKey ();
      final byte [] aDigest = aProfileDiffDigests.get (aIndex);
      if (aDigest != null)
      {
        // Found a matching entry
        aProfileDiffs.put (aIndex, new UAProfileDiff (aEntry.getValue (), aDigest));
      }
      else
      {
        LOGGER.warn ("Found profile diff data but no digest for index " + aIndex);
      }
    }
    // Consistency check
    for (final Integer aIndex : aProfileDiffDigests.keySet ())
      if (!aProfileDiffData.containsKey (aIndex))
        LOGGER.warn ("Found profile diff digest but no data for index " + aIndex);
    if (aProfileData.isEmpty () && aProfileDiffs.isEmpty ())
    {
      // This can happen if a diff digest was found, but the diff data is
      // missing!
      return null;
    }
    // And we're done
    return new UAProfile (aProfileData, aProfileDiffs);
  }

  @NonNull
  public static UAProfile getParsedUAProfile (@NonNull final IUAProfileHeaderProvider aHeaderProvider)
  {
    // Main extraction
    final UAProfile aUAProfile = getUAProfileFromRequest (aHeaderProvider);
    if (aUAProfile == null)
      return UAProfile.EMPTY;
    if (aUAProfile.isSet ())
    {
      final boolean bAdded = RW_LOCK.writeLockedBoolean (() -> UNIQUE_UA_PROFILES.add (aUAProfile));
      if (bAdded)
      {
        if (LOGGER.isDebugEnabled ())
          LOGGER.debug ("Found UA-Profile info: " + LogEscapeHelper.getEscaped (aUAProfile.toString ()));

        RW_LOCK.readLocked (() -> {
          if (s_aNewUAProfileCallback != null)
            s_aNewUAProfileCallback.accept (aUAProfile);
        });
      }
    }
    return aUAProfile;
  }

  @NonNull
  @ReturnsMutableCopy
  public static ICommonsSet <UAProfile> getAllUniqueUAProfiles ()
  {
    return RW_LOCK.readLockedGet (UNIQUE_UA_PROFILES::getClone);
  }
}
