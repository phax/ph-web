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
package com.helger.web.multipart;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.CheckForSigned;
import com.helger.annotation.WillNotClose;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.CGlobal;
import com.helger.base.array.ArrayHelper;
import com.helger.base.charset.CharsetHelper;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.nonblocking.NonBlockingByteArrayOutputStream;
import com.helger.base.state.ICloseable;
import com.helger.base.system.SystemHelper;

/**
 * <p>
 * Low level API for processing file uploads.
 * <p>
 * This class can be used to process data streams conforming to MIME 'multipart' format as defined
 * in <a href="http://www.ietf.org/rfc/rfc1867.txt">RFC 1867</a>. Arbitrarily large amounts of data
 * in the stream can be processed under constant memory usage.
 * <p>
 * The format of the stream is defined in the following way:<br>
 * <code>
 *   multipart-body := preamble 1*encapsulation close-delimiter epilogue<br>
 *   encapsulation := delimiter body CRLF<br>
 *   delimiter := "--" boundary CRLF<br>
 *   close-delimiter := "--" boudary "--"<br>
 *   preamble := &lt;ignore&gt;<br>
 *   epilogue := &lt;ignore&gt;<br>
 *   body := header-part CRLF body-part<br>
 *   header-part := 1*header CRLF<br>
 *   header := header-name ":" header-value<br>
 *   header-name := &lt;printable ascii characters except ":"&gt;<br>
 *   header-value := &lt;any ascii characters except CR &amp; LF&gt;<br>
 *   body-data := &lt;arbitrary data&gt;<br>
 * </code>
 * <p>
 * Note that body-data can contain another mulipart entity. There is limited support for single pass
 * processing of such nested streams. The nested stream is <strong>required</strong> to have a
 * boundary token of the same length as the parent stream (see {@link #setBoundary(byte[])}).
 * <p>
 * Here is an example of usage of this class.<br>
 *
 * <pre>
 * try
 * {
 *   MultipartStream multipartStream = new MultipartStream (input, boundary);
 *   boolean nextPart = multipartStream.skipPreamble ();
 *   OutputStream output;
 *   while (nextPart)
 *   {
 *     String header = multipartStream.readHeaders ();
 *     // process headers
 *     // create some output stream
 *     multipartStream.readBodyData (output);
 *     nextPart = multipartStream.readBoundary ();
 *   }
 * }
 * catch (MultipartStream.MalformedStreamException e)
 * {
 *   // the stream failed to follow required syntax
 * }
 * catch (IOException e)
 * {
 *   // a read or write error occurred
 * }
 * </pre>
 *
 * @author <a href="mailto:Rafal.Krzewski@e-point.pl">Rafal Krzewski</a>
 * @author <a href="mailto:martinc@apache.org">Martin Cooper</a>
 * @author Sean C. Sullivan
 * @version $Id: MultipartStream.java 735374 2009-01-18 02:18:45Z jochen $
 */
@NotThreadSafe
public class MultipartStream
{
  /**
   * The Carriage Return ASCII character value.
   */
  public static final byte CR = 0x0D;

  /**
   * The Line Feed ASCII character value.
   */
  public static final byte LF = 0x0A;

  /**
   * The dash (-) ASCII character value.
   */
  public static final byte DASH = 0x2D;

  /**
   * The maximum length of <code>header-part</code> that will be processed (20 kilobytes = 20480
   * bytes.).
   */
  public static final int HEADER_PART_SIZE_MAX = 20 * CGlobal.BYTES_PER_KILOBYTE;

  /**
   * The default length of the buffer used for processing a request.
   */
  private static final int DEFAULT_BUFSIZE = 4 * CGlobal.BYTES_PER_KILOBYTE;

  /**
   * A byte sequence that marks the end of <code>header-part</code> ( <code>CRLFCRLF</code>).
   */
  private static final byte [] HEADER_SEPARATOR = { CR, LF, CR, LF };

  /**
   * A byte sequence that that follows a delimiter that will be followed by an encapsulation
   * (<code>CRLF</code>).
   */
  private static final byte [] FIELD_SEPARATOR = { CR, LF };

  /**
   * A byte sequence that that follows a delimiter of the last encapsulation in the stream
   * (<code>--</code>).
   */
  private static final byte [] STREAM_TERMINATOR = { DASH, DASH };

  /**
   * A byte sequence that precedes a boundary (<code>CRLF--</code>).
   */
  private static final byte [] BOUNDARY_PREFIX = { CR, LF, DASH, DASH };

  /**
   * The input stream from which data is read.
   */
  private final InputStream m_aIS;

  /**
   * The length of the boundary token plus the leading <code>CRLF--</code>.
   */
  private int m_nBoundaryLength;

  /**
   * The amount of data, in bytes, that must be kept in the buffer in order to detect delimiters
   * reliably.
   */
  private final int m_nKeepRegion;

  /**
   * The byte sequence that partitions the stream.
   */
  private final byte [] m_aBoundary;

  /**
   * The length of the buffer used for processing the request.
   */
  private final int m_nBufSize;

  /**
   * The buffer used for processing the request.
   */
  private final byte [] m_aBuffer;

  /**
   * The index of first valid character in the buffer. <br>
   * 0 &le; head &lt; bufSize
   */
  private int m_nHead;

  /**
   * The index of last valid character in the buffer + 1. <br>
   * 0 &le; tail &le; bufSize
   */
  private int m_nTail;

  /**
   * The content encoding to use when reading headers.
   */
  private String m_sHeaderEncoding;

  /**
   * The progress notifier, if any, or null.
   */
  private final MultipartProgressNotifier m_aNotifier;

  /**
   * <p>
   * Constructs a <code>MultipartStream</code> with a custom size buffer.
   * <p>
   * Note that the buffer must be at least big enough to contain the boundary string, plus 4
   * characters for CR/LF and double dash, plus at least one byte of data. Too small a buffer size
   * setting will degrade performance.
   *
   * @param aIS
   *        The <code>InputStream</code> to serve as a data source.
   * @param aBoundary
   *        The token used for dividing the stream into <code>encapsulations</code>.
   * @param nBufSize
   *        The size of the buffer to be used, in bytes.
   * @param aNotifier
   *        The notifier, which is used for calling the progress listener, if any.
   * @see #MultipartStream(InputStream, byte[],MultipartProgressNotifier)
   */
  public MultipartStream (@WillNotClose final InputStream aIS,
                          final byte [] aBoundary,
                          final int nBufSize,
                          final MultipartProgressNotifier aNotifier)
  {
    // We prepend CR/LF to the boundary to chop trailing CR/LF from
    // body-data tokens.
    m_nBoundaryLength = aBoundary.length + BOUNDARY_PREFIX.length;
    if (nBufSize < m_nBoundaryLength + 1)
      throw new IllegalArgumentException ("The buffer size specified for the MultipartStream is too small for the boundary of length " +
                                          aBoundary.length);

    m_aIS = aIS;
    m_nBufSize = nBufSize;
    m_aBuffer = new byte [nBufSize];
    m_aNotifier = aNotifier;

    m_aBoundary = new byte [m_nBoundaryLength];
    m_nKeepRegion = m_aBoundary.length;
    System.arraycopy (BOUNDARY_PREFIX, 0, m_aBoundary, 0, BOUNDARY_PREFIX.length);
    System.arraycopy (aBoundary, 0, m_aBoundary, BOUNDARY_PREFIX.length, aBoundary.length);

    m_nHead = 0;
    m_nTail = 0;
  }

  /**
   * <p>
   * Constructs a <code>MultipartStream</code> with a default size buffer.
   *
   * @param aIS
   *        The <code>InputStream</code> to serve as a data source.
   * @param aBoundary
   *        The token used for dividing the stream into <code>encapsulations</code>.
   * @param aNotifier
   *        An object for calling the progress listener, if any.
   * @see #MultipartStream(InputStream, byte[], int, MultipartProgressNotifier)
   */
  public MultipartStream (@WillNotClose final InputStream aIS,
                          final byte [] aBoundary,
                          final MultipartProgressNotifier aNotifier)
  {
    this (aIS, aBoundary, DEFAULT_BUFSIZE, aNotifier);
  }

  /**
   * Retrieves the character encoding used when reading the headers of an individual part. When not
   * specified, or <code>null</code>, the platform default encoding is used.
   *
   * @return The encoding used to read part headers.
   */
  @Nullable
  public String getHeaderEncoding ()
  {
    return m_sHeaderEncoding;
  }

  /**
   * Specifies the character encoding to be used when reading the headers of individual parts. When
   * not specified, or <code>null</code>, the platform default encoding is used.
   *
   * @param sHeaderEncoding
   *        The encoding used to read part headers.
   */
  public void setHeaderEncoding (@Nullable final String sHeaderEncoding)
  {
    m_sHeaderEncoding = sHeaderEncoding;
  }

  /**
   * Reads a byte from the <code>buffer</code>, and refills it as necessary.
   *
   * @return The next byte from the input stream.
   * @throws IOException
   *         if there is no more data available.
   */
  public byte readByte () throws IOException
  {
    // Buffer depleted ?
    if (m_nHead == m_nTail)
    {
      m_nHead = 0;
      // Refill.
      m_nTail = m_aIS.read (m_aBuffer, m_nHead, m_nBufSize);
      if (m_nTail == -1)
      {
        // No more data available.
        throw new IOException ("No more data is available");
      }
      if (m_aNotifier != null)
      {
        m_aNotifier.noteBytesRead (m_nTail);
      }
    }
    return m_aBuffer[m_nHead++];
  }

  /**
   * Skips a <code>boundary</code> token, and checks whether more <code>encapsulations</code> are
   * contained in the stream.
   *
   * @return <code>true</code> if there are more encapsulations in this stream; <code>false</code>
   *         otherwise.
   * @throws MultipartMalformedStreamException
   *         if the stream ends unexpectedly or fails to follow required syntax.
   */
  public boolean readBoundary () throws MultipartMalformedStreamException
  {
    final byte [] marker = new byte [2];
    boolean bNextChunk = false;

    m_nHead += m_nBoundaryLength;
    try
    {
      marker[0] = readByte ();
      if (marker[0] == LF)
      {
        // Work around IE5 Mac bug with input type=image.
        // Because the boundary delimiter, not including the trailing
        // CRLF, must not appear within any file (RFC 2046, section
        // 5.1.1), we know the missing CR is due to a buggy browser
        // rather than a file containing something similar to a
        // boundary.
        return true;
      }

      marker[1] = readByte ();
      if (ArrayHelper.startsWith (marker, STREAM_TERMINATOR))
        bNextChunk = false;
      else
        if (ArrayHelper.startsWith (marker, FIELD_SEPARATOR))
          bNextChunk = true;
        else
          throw new MultipartMalformedStreamException ("Unexpected characters follow a boundary");
    }
    catch (final IOException ex)
    {
      throw new MultipartMalformedStreamException ("Stream ended unexpectedly", ex);
    }
    return bNextChunk;
  }

  /**
   * <p>
   * Changes the boundary token used for partitioning the stream.
   * <p>
   * This method allows single pass processing of nested multipart streams.
   * <p>
   * The boundary token of the nested stream is <code>required</code> to be of the same length as
   * the boundary token in parent stream.
   * <p>
   * Restoring the parent stream boundary token after processing of a nested stream is left to the
   * application.
   *
   * @param aBoundary
   *        The boundary to be used for parsing of the nested stream.
   * @throws MultipartIllegalBoundaryException
   *         if the <code>boundary</code> has a different length than the one being currently
   *         parsed.
   */
  public void setBoundary (@NonNull final byte [] aBoundary) throws MultipartIllegalBoundaryException
  {
    ValueEnforcer.notNull (aBoundary, "Boundary");
    if (aBoundary.length != m_nBoundaryLength - BOUNDARY_PREFIX.length)
      throw new MultipartIllegalBoundaryException ("The length of a boundary token can not be changed");
    System.arraycopy (aBoundary, 0, m_aBoundary, BOUNDARY_PREFIX.length, aBoundary.length);
  }

  /**
   * <p>
   * Reads the <code>header-part</code> of the current <code>encapsulation</code>.
   * <p>
   * Headers are returned verbatim to the input stream, including the trailing <code>CRLF</code>
   * marker. Parsing is left to the application.
   *
   * @return The <code>header-part</code> of the current encapsulation.
   * @throws MultipartMalformedStreamException
   *         if the stream ends unexpectedly.
   */
  @NonNull
  public String readHeaders () throws MultipartMalformedStreamException
  {
    // to support multi-byte characters
    try (final NonBlockingByteArrayOutputStream aBAOS = new NonBlockingByteArrayOutputStream ())
    {
      int nHeaderSepIndex = 0;
      int nSize = 0;
      while (nHeaderSepIndex < HEADER_SEPARATOR.length)
      {
        byte nByte;
        try
        {
          nByte = readByte ();
        }
        catch (final IOException ex)
        {
          throw new MultipartMalformedStreamException ("Stream ended unexpectedly after " + nSize + " bytes", ex);
        }
        if (++nSize > HEADER_PART_SIZE_MAX)
        {
          throw new MultipartMalformedStreamException ("Header section has more than " +
                                                       HEADER_PART_SIZE_MAX +
                                                       " bytes (maybe it is not properly terminated)");
        }
        if (nByte == HEADER_SEPARATOR[nHeaderSepIndex])
          nHeaderSepIndex++;
        else
          nHeaderSepIndex = 0;
        aBAOS.write (nByte);
      }

      final Charset aCharsetToUse = CharsetHelper.getCharsetFromNameOrDefault (m_sHeaderEncoding,
                                                                               SystemHelper.getSystemCharset ());
      return aBAOS.getAsString (aCharsetToUse);
    }
  }

  /**
   * <p>
   * Reads <code>body-data</code> from the current <code>encapsulation</code> and writes its
   * contents into the output <code>Stream</code>.
   * <p>
   * Arbitrary large amounts of data can be processed by this method using a constant size buffer.
   * (see {@link #MultipartStream(InputStream, byte[], int, MultipartProgressNotifier)} ).
   *
   * @return the amount of data read.
   * @throws MultipartMalformedStreamException
   *         if the stream ends unexpectedly.
   * @throws IOException
   *         if an i/o error occurs.
   */
  public int readBodyData () throws IOException
  {
    final InputStream aIS = createInputStream ();
    final byte [] aBuffer = new byte [8192];
    int nTotalBytesRead = 0;
    int nBytesRead;
    do
    {
      // Blocking read
      nBytesRead = aIS.read (aBuffer);
      if (nBytesRead > 0)
        nTotalBytesRead += nBytesRead;
    } while (nBytesRead >= 0);
    return nTotalBytesRead;
  }

  /**
   * Creates a new {@link MultipartItemInputStream}.
   *
   * @return A new instance of {@link MultipartItemInputStream}.
   */
  @NonNull
  public MultipartItemInputStream createInputStream ()
  {
    return new MultipartItemInputStream ();
  }

  /**
   * <p>
   * Reads <code>body-data</code> from the current <code>encapsulation</code> and discards it.
   * <p>
   * Use this method to skip encapsulations you don't need or don't understand.
   *
   * @return The amount of data discarded.
   * @throws MultipartMalformedStreamException
   *         if the stream ends unexpectedly.
   * @throws IOException
   *         if an i/o error occurs.
   */
  public int discardBodyData () throws IOException
  {
    return readBodyData ();
  }

  /**
   * Finds the beginning of the first <code>encapsulation</code>.
   *
   * @return <code>true</code> if an <code>encapsulation</code> was found in the stream.
   * @throws IOException
   *         if an i/o error occurs.
   */
  public boolean skipPreamble () throws IOException
  {
    // First delimiter may be not preceeded with a CRLF.
    System.arraycopy (m_aBoundary, 2, m_aBoundary, 0, m_aBoundary.length - 2);
    m_nBoundaryLength = m_aBoundary.length - 2;
    try
    {
      // Discard all data up to the delimiter.
      discardBodyData ();

      // Read boundary - if succeded, the stream contains an
      // encapsulation.
      return readBoundary ();
    }
    catch (final MultipartMalformedStreamException e)
    {
      return false;
    }
    finally
    {
      // Restore delimiter.
      System.arraycopy (m_aBoundary, 0, m_aBoundary, 2, m_aBoundary.length - 2);
      m_nBoundaryLength = m_aBoundary.length;
      m_aBoundary[0] = CR;
      m_aBoundary[1] = LF;
    }
  }

  /**
   * Searches for a byte of specified value in the <code>buffer</code>, starting at the specified
   * <code>position</code>.
   *
   * @param nValue
   *        The value to find.
   * @param nPos
   *        The starting position for searching.
   * @return The position of byte found, counting from beginning of the <code>buffer</code>, or
   *         <code>-1</code> if not found.
   */
  @CheckForSigned
  protected int findByte (final byte nValue, final int nPos)
  {
    for (int i = nPos; i < m_nTail; i++)
      if (m_aBuffer[i] == nValue)
        return i;
    return -1;
  }

  /**
   * Searches for the <code>boundary</code> in the <code>buffer</code> region delimited by
   * <code>head</code> and <code>tail</code>.
   *
   * @return The position of the boundary found, counting from the beginning of the
   *         <code>buffer</code>, or <code>-1</code> if not found.
   */
  protected int findSeparator ()
  {
    int nFirst;
    int nMatch = 0;
    final int nMaxPos = m_nTail - m_nBoundaryLength;
    for (nFirst = m_nHead; nFirst <= nMaxPos && nMatch != m_nBoundaryLength; nFirst++)
    {
      nFirst = findByte (m_aBoundary[0], nFirst);
      if (nFirst == -1 || nFirst > nMaxPos)
        return -1;

      for (nMatch = 1; nMatch < m_nBoundaryLength; nMatch++)
        if (m_aBuffer[nFirst + nMatch] != m_aBoundary[nMatch])
          break;
    }
    if (nMatch == m_nBoundaryLength)
      return nFirst - 1;
    return -1;
  }

  /**
   * An {@link InputStream} for reading an items contents.
   */
  public final class MultipartItemInputStream extends InputStream implements ICloseable
  {
    /**
     * Offset when converting negative bytes to integers.
     */
    private static final int BYTE_POSITIVE_OFFSET = 256;

    /**
     * The number of bytes, which have been read so far.
     */
    private long m_nTotal;
    /**
     * The number of bytes, which must be hold, because they might be a part of the boundary.
     */
    private int m_nPad;
    /**
     * The current offset in the buffer.
     */
    private int m_nPos;
    /**
     * Whether the stream is already closed.
     */
    private boolean m_bClosed;

    /**
     * Creates a new instance.
     */
    MultipartItemInputStream ()
    {
      _findSeparator ();
    }

    /**
     * Called for finding the separator.
     */
    private void _findSeparator ()
    {
      m_nPos = MultipartStream.this.findSeparator ();
      if (m_nPos == -1)
      {
        if (m_nTail - m_nHead > m_nKeepRegion)
          m_nPad = m_nKeepRegion;
        else
          m_nPad = m_nTail - m_nHead;
      }
    }

    /**
     * Returns the number of bytes, which have been read by the stream.
     *
     * @return Number of bytes, which have been read so far.
     */
    public long getBytesRead ()
    {
      return m_nTotal;
    }

    /**
     * Returns the number of bytes, which are currently available, without blocking.
     *
     * @throws IOException
     *         An I/O error occurs.
     * @return Number of bytes in the buffer.
     */
    @Override
    public int available () throws IOException
    {
      if (m_nPos == -1)
        return m_nTail - m_nHead - m_nPad;
      return m_nPos - m_nHead;
    }

    /**
     * Returns the next byte in the stream.
     *
     * @return The next byte in the stream, as a non-negative integer, or -1 for EOF.
     * @throws IOException
     *         An I/O error occurred.
     */
    @Override
    public int read () throws IOException
    {
      if (m_bClosed)
        throw new MultipartItemSkippedException ();

      if (available () == 0)
        if (_makeAvailable () == 0)
          return -1;

      ++m_nTotal;
      final int nByte = m_aBuffer[m_nHead++];
      if (nByte >= 0)
        return nByte;

      return nByte + BYTE_POSITIVE_OFFSET;
    }

    /**
     * Reads bytes into the given buffer.
     *
     * @param aBuf
     *        The destination buffer, where to write to.
     * @param nOfs
     *        Offset of the first byte in the buffer.
     * @param nLen
     *        Maximum number of bytes to read.
     * @return Number of bytes, which have been actually read, or -1 for EOF.
     * @throws IOException
     *         An I/O error occurred.
     */
    @Override
    public int read (final byte [] aBuf, final int nOfs, final int nLen) throws IOException
    {
      if (m_bClosed)
        throw new MultipartItemSkippedException ();

      if (nLen == 0)
        return 0;

      int nRead = available ();
      if (nRead == 0)
      {
        nRead = _makeAvailable ();
        if (nRead == 0)
          return -1;
      }
      nRead = Math.min (nRead, nLen);
      System.arraycopy (m_aBuffer, m_nHead, aBuf, nOfs, nRead);
      m_nHead += nRead;
      m_nTotal += nRead;
      return nRead;
    }

    /**
     * Closes the input stream but NOT the underlying InputStream.
     *
     * @throws IOException
     *         An I/O error occurred.
     */
    @Override
    public void close () throws IOException
    {
      close (false);
    }

    /**
     * Closes the input stream.
     *
     * @param bCloseUnderlying
     *        Whether to close the underlying stream (hard close)
     * @throws IOException
     *         An I/O error occurred.
     */
    public void close (final boolean bCloseUnderlying) throws IOException
    {
      if (m_bClosed)
        return;

      if (bCloseUnderlying)
      {
        m_bClosed = true;
        m_aIS.close ();
      }
      else
      {
        // Read completely
        while (true)
        {
          int nAvail = available ();
          if (nAvail == 0)
          {
            nAvail = _makeAvailable ();
            if (nAvail == 0)
              break;
          }
          skip (nAvail);
        }
      }
      m_bClosed = true;
    }

    /**
     * Skips the given number of bytes.
     *
     * @param nBytes
     *        Number of bytes to skip.
     * @return The number of bytes, which have actually been skipped.
     * @throws IOException
     *         An I/O error occurred.
     */
    @Override
    public long skip (final long nBytes) throws IOException
    {
      if (m_bClosed)
        throw new MultipartItemSkippedException ();

      int nAvailable = available ();
      if (nAvailable == 0)
      {
        nAvailable = _makeAvailable ();
        if (nAvailable == 0)
          return 0;
      }
      final int nSkipped = (int) Math.min (nAvailable, nBytes);
      m_nHead += nSkipped;
      return nSkipped;
    }

    /**
     * Attempts to read more data.
     *
     * @return Number of available bytes
     * @throws IOException
     *         An I/O error occurred.
     */
    private int _makeAvailable () throws IOException
    {
      if (m_nPos != -1)
        return 0;

      // Move the data to the beginning of the buffer.
      m_nTotal += m_nTail - m_nHead - m_nPad;
      System.arraycopy (m_aBuffer, m_nTail - m_nPad, m_aBuffer, 0, m_nPad);

      // Refill buffer with new data.
      m_nHead = 0;
      m_nTail = m_nPad;

      while (true)
      {
        final int nBytesRead = m_aIS.read (m_aBuffer, m_nTail, m_nBufSize - m_nTail);
        if (nBytesRead == -1)
        {
          // The last pad amount is left in the buffer.
          // Boundary can't be in there so signal an error
          // condition.
          throw new MultipartMalformedStreamException ("Stream ended unexpectedly; Reading at ofs " +
                                                       m_nTail +
                                                       " for " +
                                                       (m_nBufSize - m_nTail) +
                                                       " bytes");
        }
        if (m_aNotifier != null)
          m_aNotifier.noteBytesRead (nBytesRead);
        m_nTail += nBytesRead;

        _findSeparator ();
        final int nAvailable = available ();

        if (nAvailable > 0 || m_nPos != -1)
          return nAvailable;
      }
    }

    /**
     * Returns, whether the stream is closed.
     *
     * @return True, if the stream is closed, otherwise false.
     */
    public boolean isClosed ()
    {
      return m_bClosed;
    }
  }
}
