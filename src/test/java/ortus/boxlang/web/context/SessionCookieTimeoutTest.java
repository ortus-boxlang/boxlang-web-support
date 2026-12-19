/**
 * [BoxLang]
 *
 * Copyright [2023] [Ortus Solutions, Corp]
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ortus.boxlang.web.context;

import static com.google.common.truth.Truth.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ortus.boxlang.runtime.scopes.Key;
import ortus.boxlang.runtime.types.IStruct;
import ortus.boxlang.runtime.types.Struct;
import ortus.boxlang.web.exchange.BoxCookie;
import ortus.boxlang.web.util.BaseWebTest;
import ortus.boxlang.web.util.KeyDictionary;
import ortus.boxlang.web.util.MockHTTPExchange;

/**
 * Verifies how the application {@code sessionCookie.timeout} setting is converted into the session cookie's expiration.
 */
public class SessionCookieTimeoutTest extends BaseWebTest {

	/**
	 * Configures the application session cookie timeout and flushes the response to produce the session cookie.
	 *
	 * @param timeout The raw {@code sessionCookie.timeout} value from the application settings
	 *
	 * @return The session cookie added to the response
	 */
	private BoxCookie issueSessionCookie( Object timeout ) {
		IStruct settings = context.getApplicationListener().getSettings();
		settings.put( Key.sessionManagement, true );
		settings.put( Key.setClientCookies, true );
		settings.put( KeyDictionary.sessionCookie, Struct.of( Key.timeout, timeout ) );
		context.clearConfigCache();
		finalizeRequest();
		BoxCookie[] cookies = ( ( MockHTTPExchange ) mockExchange ).getResponseCookies();
		return cookies[ cookies.length - 1 ];
	}

	/**
	 * Verifies an integer number of days is accepted and converted to seconds, matching Adobe CF's documented form.
	 */
	@Test
	@DisplayName( "Integer days are converted to an expiration timestamp" )
	public void testIntegerDays() {
		long		before		= System.currentTimeMillis();
		BoxCookie	cookie		= issueSessionCookie( 7 );
		long		after		= System.currentTimeMillis();
		long		dayMillis	= Duration.ofDays( 1 ).toMillis();

		assertThat( cookie.getExpires().getTime() ).isAtLeast( before + 7 * dayMillis );
		assertThat( cookie.getExpires().getTime() ).isAtMost( after + 7 * dayMillis );
	}

	/**
	 * Verifies fractional days preserve sub-day precision down to seconds, matching Adobe CF and Lucee.
	 */
	@Test
	@DisplayName( "Fractional days are converted to seconds" )
	public void testFractionalDays() {
		long		before		= System.currentTimeMillis();
		BoxCookie	cookie		= issueSessionCookie( 0.5 );
		long		after		= System.currentTimeMillis();
		long		halfDay		= Duration.ofHours( 12 ).toMillis();

		assertThat( cookie.getExpires().getTime() ).isAtLeast( before + halfDay );
		assertThat( cookie.getExpires().getTime() ).isAtMost( after + halfDay );
	}

	/**
	 * Verifies numeric strings are interpreted as days, matching Adobe CF and Lucee.
	 */
	@Test
	@DisplayName( "Numeric strings are interpreted as days" )
	public void testNumericString() {
		long		before		= System.currentTimeMillis();
		BoxCookie	cookie		= issueSessionCookie( "0.5" );
		long		after		= System.currentTimeMillis();
		long		halfDay		= Duration.ofHours( 12 ).toMillis();

		assertThat( cookie.getExpires().getTime() ).isAtLeast( before + halfDay );
		assertThat( cookie.getExpires().getTime() ).isAtMost( after + halfDay );
	}

	/**
	 * Verifies Lucee's comma-delimited timespan string is parsed as days, hours, minutes, and seconds.
	 */
	@Test
	@DisplayName( "Comma-delimited timespan strings are supported" )
	public void testTimespanString() {
		long		before		= System.currentTimeMillis();
		BoxCookie	cookie		= issueSessionCookie( "0,0,30,0" );
		long		after		= System.currentTimeMillis();
		long		thirtyMin	= Duration.ofMinutes( 30 ).toMillis();

		assertThat( cookie.getExpires().getTime() ).isAtLeast( before + thirtyMin );
		assertThat( cookie.getExpires().getTime() ).isAtMost( after + thirtyMin );
	}

	/**
	 * Verifies a {@link Duration} is still honored as a relative timeout.
	 */
	@Test
	@DisplayName( "Duration is honored as a relative timeout" )
	public void testDuration() {
		long		before		= System.currentTimeMillis();
		BoxCookie	cookie		= issueSessionCookie( Duration.ofMinutes( 15 ) );
		long		after		= System.currentTimeMillis();
		long		fifteenMin	= Duration.ofMinutes( 15 ).toMillis();

		assertThat( cookie.getExpires().getTime() ).isAtLeast( before + fifteenMin );
		assertThat( cookie.getExpires().getTime() ).isAtMost( after + fifteenMin );
	}

	/**
	 * Verifies a negative timeout creates a browser-session cookie with no Expires or Max-Age attribute.
	 */
	@Test
	@DisplayName( "Negative timeout creates a browser-session cookie" )
	public void testNegativeOneIsBrowserSessionCookie() {
		BoxCookie	cookie	= issueSessionCookie( -1 );
		String		header	= cookie.toSetCookieHeader();

		assertThat( cookie.getExpires() ).isNull();
		assertThat( cookie.getMaxAge() ).isNull();
		assertThat( header ).doesNotContain( "Expires=" );
		assertThat( header ).doesNotContain( "Max-Age=" );
	}

	/**
	 * Verifies known date classes are treated as absolute expiration timestamps rather than day counts.
	 */
	@Test
	@DisplayName( "Known date classes are treated as absolute expiration timestamps" )
	public void testAbsoluteDate() {
		Date absoluteExpiry = Date.from( Instant.parse( "2030-01-02T03:04:05Z" ) );

		BoxCookie cookie = issueSessionCookie( absoluteExpiry );

		assertThat( cookie.getExpires() ).isEqualTo( absoluteExpiry );
	}
}
