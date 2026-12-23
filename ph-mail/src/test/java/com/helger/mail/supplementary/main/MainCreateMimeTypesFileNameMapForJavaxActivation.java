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
package com.helger.mail.supplementary.main;

import java.io.File;
import java.io.PrintWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.io.stream.StreamHelper;
import com.helger.base.string.StringImplode;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.CommonsLinkedHashSet;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsOrderedSet;
import com.helger.commons.vendor.VendorInfo;
import com.helger.xml.util.mime.MimeTypeInfo;
import com.helger.xml.util.mime.MimeTypeInfoManager;

public final class MainCreateMimeTypesFileNameMapForJavaxActivation
{
  private static final Logger LOGGER = LoggerFactory.getLogger (MainCreateMimeTypesFileNameMapForJavaxActivation.class);

  /**
   * Create the mime.types file that is read by javax.activation. See class
   * javax.annotation.MimetypesFileTypeMap
   *
   * @param args
   *        ignore
   * @throws Exception
   *         if anything goes wrong
   */
  public static void main (final String [] args) throws Exception
  {
    final String sDestPath = "src/main/resources/META-INF/mime.types";
    Writer aWriter = null;
    try
    {
      // build map from MimeType to list of extensions
      final ICommonsMap <String, ICommonsOrderedSet <String>> aMap = new CommonsHashMap <> ();

      for (final MimeTypeInfo aInfo : MimeTypeInfoManager.getDefaultInstance ().getAllMimeTypeInfos ())
        for (final String sExt : aInfo.getAllExtensions ())
        {
          // Skip the one empty extension!
          if (sExt.length () > 0)
            for (final String sMimeType : aInfo.getAllMimeTypeStrings ())
              aMap.computeIfAbsent (sMimeType, k -> new CommonsLinkedHashSet <> ()).add (sExt);
        }

      // write file in format iso-8859-1!
      aWriter = new PrintWriter (new File (sDestPath), StandardCharsets.ISO_8859_1.name ());

      // write header
      for (final String sLine : VendorInfo.getFileHeaderLines ())
        aWriter.write ("# " + sLine + '\n');
      aWriter.write ("#\n");
      aWriter.write ("# Created on: " + ZonedDateTime.now (Clock.systemUTC ()).toString () + "\n");
      aWriter.write ("# Created by: " + MainCreateMimeTypesFileNameMapForJavaxActivation.class.getName () + "\n");
      aWriter.write ("#\n");

      // write MIME type mapping
      for (final Map.Entry <String, ICommonsOrderedSet <String>> aEntry : aMap.getSortedByKey (Comparator.naturalOrder ())
                                                                              .entrySet ())
        aWriter.write ("type=" + aEntry.getKey () + " exts=" + StringImplode.getImploded (',', aEntry.getValue ()) + "\n");

      // done
      aWriter.flush ();
      aWriter.close ();
      LOGGER.info ("Done creating " + sDestPath);
    }
    finally
    {
      StreamHelper.close (aWriter);
    }
  }
}
