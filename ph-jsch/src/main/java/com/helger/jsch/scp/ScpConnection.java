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
package com.helger.jsch.scp;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.nonblocking.NonBlockingByteArrayOutputStream;
import com.helger.base.io.stream.StreamHelper;
import com.helger.base.string.StringReplace;
import com.helger.collection.stack.NonBlockingStack;
import com.helger.jsch.session.ISessionFactory;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;

/**
 * Based on protocol information found
 * <a href="https://blogs.oracle.com/janp/entry/how_the_scp_protocol_works" >here</a>
 *
 * @author LTHEISEN
 */
@NotThreadSafe
public class ScpConnection implements Closeable
{
  private static final Logger LOGGER = LoggerFactory.getLogger (ScpConnection.class);

  private final ChannelExec m_aChannel;
  private final NonBlockingStack <ICurrentEntry> m_aEntryStack = new NonBlockingStack <> ();
  private final InputStream m_aIS;
  private final OutputStream m_aOS;
  private final Session m_aSession;

  public ScpConnection (@NonNull final ISessionFactory aSessionFactory,
                        final String sPath,
                        @NonNull final EScpMode eScpMode,
                        @Nullable final ECopyMode eCopyMode) throws JSchException, IOException
  {
    ValueEnforcer.notNull (aSessionFactory, "SessionFactory");
    ValueEnforcer.notNull (eScpMode, "ScpMode");

    m_aSession = aSessionFactory.createSession ();
    if (!m_aSession.isConnected ())
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("connecting session");
      m_aSession.connect ();
    }

    ChannelExec aChannel = null;
    try
    {
      final String sCommand = _getCommand (eScpMode, eCopyMode, sPath);
      aChannel = (ChannelExec) m_aSession.openChannel ("exec");

      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("setting exec command to '" + sCommand + "'");
      aChannel.setCommand (sCommand);

      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("connecting channel");
      aChannel.connect ();

      m_aChannel = aChannel;
      m_aOS = aChannel.getOutputStream ();
      m_aIS = aChannel.getInputStream ();

      if (eScpMode == EScpMode.FROM)
        _writeAck ();
      else
        if (eScpMode == EScpMode.TO)
          _checkAck ();
    }
    catch (final JSchException | IOException | RuntimeException ex)
    {
      // Don't leak the channel and the session
      if (aChannel != null && aChannel.isConnected ())
        aChannel.disconnect ();
      if (m_aSession.isConnected ())
        m_aSession.disconnect ();
      throw ex;
    }
  }

  @NonNull
  @Nonempty
  private static String _getCommand (@NonNull final EScpMode eScpMode,
                                     @Nullable final ECopyMode eCopyMode,
                                     @NonNull final String sPath)
  {
    final StringBuilder aSB = switch (eScpMode)
    {
      case TO -> new StringBuilder ("scp -tq");
      case FROM -> new StringBuilder ("scp -fq");
      default -> throw new IllegalStateException ();
    };
    if (eCopyMode == ECopyMode.RECURSIVE)
      aSB.append ('r');
    // Quote the path, as it is interpreted by the remote shell
    return aSB.append (" '").append (StringReplace.replaceAll (sPath, "'", "'\\''")).append ('\'').toString ();
  }

  /**
   * Throws an JSchIOException if ack was in error. Ack codes are:
   *
   * <pre>
   *   0 for success,
   *   1 for error,
   *   2 for fatal error
   * </pre>
   *
   * Also throws, IOException if unable to read from the InputStream. If nothing was thrown, ack was
   * a success.
   */
  private int _checkAck () throws IOException
  {
    if (LOGGER.isTraceEnabled ())
      LOGGER.trace ("wait for ack");
    final int nAck = m_aIS.read ();
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("ack response: '" + nAck + "'");

    if (nAck == 1 || nAck == 2)
    {
      final StringBuilder aSB = new StringBuilder ();
      int nChar;
      while ((nChar = m_aIS.read ()) != '\n')
      {
        if (nChar == -1)
          break;
        aSB.append ((char) nChar);
      }
      throw new IOException (aSB.toString ());
    }

    return nAck;
  }

  public void close () throws IOException
  {
    IOException aToThrow = null;
    try
    {
      while (!m_aEntryStack.isEmpty ())
      {
        m_aEntryStack.pop ().complete ();
      }
    }
    catch (final IOException ex)
    {
      aToThrow = ex;
    }

    StreamHelper.close (m_aOS);
    StreamHelper.close (m_aIS);

    if (m_aChannel != null && m_aChannel.isConnected ())
    {
      m_aChannel.disconnect ();
    }
    if (m_aSession != null && m_aSession.isConnected ())
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("disconnecting session");
      m_aSession.disconnect ();
    }

    if (aToThrow != null)
      throw aToThrow;
  }

  public void closeEntry () throws IOException
  {
    m_aEntryStack.pop ().complete ();
  }

  @Nullable
  public InputStream getCurrentInputStream ()
  {
    if (m_aEntryStack.isEmpty ())
      return null;
    final ICurrentEntry aEntry = m_aEntryStack.peek ();
    return aEntry instanceof final InputStream aIS ? aIS : null;
  }

  @Nullable
  public OutputStream getCurrentOuputStream ()
  {
    if (m_aEntryStack.isEmpty ())
      return null;
    final ICurrentEntry aEntry = m_aEntryStack.peek ();
    return aEntry instanceof final OutputStream aOS ? aOS : null;
  }

  @Nullable
  public ScpEntry getNextEntry () throws IOException
  {
    if (!m_aEntryStack.isEmpty () && !m_aEntryStack.peek ().isDirectoryEntry ())
    {
      closeEntry ();
    }

    final ScpEntry aEntry = _parseMessage ();
    if (aEntry == null)
      return null;

    if (aEntry.isEndOfDirectory ())
    {
      while (!m_aEntryStack.isEmpty ())
      {
        final boolean bIsDirectory = m_aEntryStack.peek ().isDirectoryEntry ();
        closeEntry ();
        if (bIsDirectory)
          break;
      }
    }
    else
      if (aEntry.isDirectory ())
      {
        m_aEntryStack.push (new InputDirectoryEntry ());
      }
      else
      {
        m_aEntryStack.push (new EntryInputStream (aEntry));
      }
    return aEntry;
  }

  /**
   * Parses SCP protocol messages, for example:
   *
   * <pre>
   *     File:          C0640 13 test.txt
   *     Directory:     D0750 0 testdir
   *     End Directory: E
   * </pre>
   *
   * @return An ScpEntry for a file (C), directory (D), end of directory (E), or null when no more
   *         messages are available.
   * @throws IOException
   */
  @Nullable
  private ScpEntry _parseMessage () throws IOException
  {
    final int nAck = _checkAck ();
    if (nAck == -1)
    {
      // end of stream
      return null;
    }

    final char cType = (char) nAck;

    final ScpEntry aScpEntry;
    if (cType == 'E')
    {
      aScpEntry = ScpEntry.newEndOfDirectory ();
      // read and discard the \n
      _readMessageSegment ();
    }
    else
      if (cType == 'C' || cType == 'D')
      {
        final String sMode = _readMessageSegment ();
        final String sSize = _readMessageSegment ();
        if (sSize == null)
          return null;

        final long nSize = Long.parseLong (sSize);
        final String sName = _readMessageSegment ();
        if (sName == null)
          return null;

        aScpEntry = cType == 'C' ? ScpEntry.newFile (sName, nSize, sMode) : ScpEntry.newDirectory (sName, sMode);
      }
      else
      {
        throw new IllegalStateException ("unknown protocol message type " + cType);
      }

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("read '" + aScpEntry.getAsString () + "'");
    return aScpEntry;
  }

  public void putNextEntry (final String sName) throws IOException
  {
    putNextEntry (ScpEntry.newDirectory (sName));
  }

  public void putNextEntry (final String sName, final long nSize) throws IOException
  {
    putNextEntry (ScpEntry.newFile (sName, nSize));
  }

  public void putNextEntry (@NonNull final ScpEntry aEntry) throws IOException
  {
    if (aEntry.isEndOfDirectory ())
    {
      while (!m_aEntryStack.isEmpty ())
      {
        final boolean bIsDirectory = m_aEntryStack.peek ().isDirectoryEntry ();
        closeEntry ();
        if (bIsDirectory)
          break;
      }
      return;
    }
    if (!m_aEntryStack.isEmpty ())
    {
      final ICurrentEntry aCurrentEntry = m_aEntryStack.peek ();
      if (!aCurrentEntry.isDirectoryEntry ())
      {
        // auto close previous file entry
        closeEntry ();
      }
    }

    if (aEntry.isDirectory ())
    {
      m_aEntryStack.push (new OutputDirectoryEntry (aEntry));
    }
    else
    {
      m_aEntryStack.push (new EntryOutputStream (aEntry));
    }
  }

  @Nullable
  private String _readMessageSegment () throws IOException
  {
    try (final NonBlockingByteArrayOutputStream aBAOS = new NonBlockingByteArrayOutputStream (1024))
    {
      while (true)
      {
        final byte nByte = (byte) m_aIS.read ();
        // end of stream
        if (nByte == -1)
          return null;
        if (nByte == ' ' || nByte == '\n')
          break;
        aBAOS.write (nByte);
      }
      return aBAOS.getAsString (StandardCharsets.US_ASCII);
    }
  }

  private void _writeAck () throws IOException
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("writing ack");
    m_aOS.write ((byte) 0);
    m_aOS.flush ();
  }

  private void _writeMessage (final String sMessage) throws IOException
  {
    _writeMessage (sMessage.getBytes (StandardCharsets.US_ASCII));
  }

  private void _writeMessage (final byte... aMessage) throws IOException
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("writing message: '" + new String (aMessage, StandardCharsets.US_ASCII) + "'");
    m_aOS.write (aMessage);
    m_aOS.flush ();
    _checkAck ();
  }

  private interface ICurrentEntry
  {
    void complete () throws IOException;

    boolean isDirectoryEntry ();
  }

  private class InputDirectoryEntry implements ICurrentEntry
  {
    private InputDirectoryEntry () throws IOException
    {
      _writeAck ();
    }

    public void complete () throws IOException
    {
      _writeAck ();
    }

    public boolean isDirectoryEntry ()
    {
      return true;
    }
  }

  private class OutputDirectoryEntry implements ICurrentEntry
  {
    private OutputDirectoryEntry (final ScpEntry aEntry) throws IOException
    {
      _writeMessage ("D" + aEntry.getMode () + " 0 " + aEntry.getName () + "\n");
    }

    public void complete () throws IOException
    {
      _writeMessage ("E\n");
    }

    public boolean isDirectoryEntry ()
    {
      return true;
    }
  }

  private class EntryInputStream extends InputStream implements ICurrentEntry
  {
    private final ScpEntry m_aEntry;
    private long m_nIOCount;
    private boolean m_bClosed;

    public EntryInputStream (final ScpEntry aEntry) throws IOException
    {
      m_aEntry = aEntry;
      m_nIOCount = 0L;

      _writeAck ();
      m_bClosed = false;
    }

    @Override
    public void close () throws IOException
    {
      if (!m_bClosed)
      {
        if (!_isComplete ())
        {
          throw new IOException ("stream not finished (" + m_nIOCount + "!=" + m_aEntry.getSize () + ")");
        }
        _writeAck ();
        _checkAck ();
        m_bClosed = true;
      }
    }

    public void complete () throws IOException
    {
      close ();
    }

    private void _increment (@Nonnegative final int nCount)
    {
      m_nIOCount += nCount;
    }

    private boolean _isComplete ()
    {
      return m_nIOCount == m_aEntry.getSize ();
    }

    public boolean isDirectoryEntry ()
    {
      return false;
    }

    @Override
    public int read () throws IOException
    {
      if (_isComplete ())
        return -1;

      _increment (1);
      return m_aIS.read ();
    }

    @Override
    public int read (final byte [] aBuf, final int nOfs, final int nLen) throws IOException
    {
      if (_isComplete ())
        return -1;

      // Never read beyond the end of the entry
      final int nMaxLen = (int) Math.min (nLen, m_aEntry.getSize () - m_nIOCount);
      final int nBytesRead = m_aIS.read (aBuf, nOfs, nMaxLen);
      if (nBytesRead > 0)
        _increment (nBytesRead);
      return nBytesRead;
    }
  }

  private class EntryOutputStream extends OutputStream implements ICurrentEntry
  {
    private final ScpEntry m_aEntry;
    private long m_nIOCount;
    private boolean m_bClosed;

    public EntryOutputStream (final ScpEntry aEntry) throws IOException
    {
      m_aEntry = aEntry;
      m_nIOCount = 0L;

      _writeMessage ("C" + aEntry.getMode () + " " + aEntry.getSize () + " " + aEntry.getName () + "\n");
      m_bClosed = false;
    }

    @Override
    public void close () throws IOException
    {
      if (!m_bClosed)
      {
        if (!_isComplete ())
          throw new IOException ("stream not finished (" + m_nIOCount + "!=" + m_aEntry.getSize () + ")");
        _writeMessage ((byte) 0);
        m_bClosed = true;
      }
    }

    public void complete () throws IOException
    {
      close ();
    }

    private void _increment (@Nonnegative final int nCount) throws IOException
    {
      if (m_nIOCount + nCount > m_aEntry.getSize ())
        throw new IOException ("too many bytes written for file " + m_aEntry.getName ());
      m_nIOCount += nCount;
    }

    private boolean _isComplete ()
    {
      return m_nIOCount == m_aEntry.getSize ();
    }

    public boolean isDirectoryEntry ()
    {
      return false;
    }

    @Override
    public void write (final int nByte) throws IOException
    {
      _increment (1);
      m_aOS.write (nByte);
    }

    @Override
    public void write (final byte [] aBuf, final int nOfs, final int nLen) throws IOException
    {
      _increment (nLen);
      m_aOS.write (aBuf, nOfs, nLen);
    }
  }
}
