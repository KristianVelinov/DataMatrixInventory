package com.inventory.common.auth;

/**
 * Who is making a request, as established before its handler runs. Parts that the route does
 * not require are absent.
 */
public final class Caller {

    private static final Caller ANONYMOUS = new Caller(null, null, null);

    private final Account account;
    private final String token;
    private final GroupId group;

    private Caller(Account account, String token, GroupId group) {
        this.account = account;
        this.token = token;
        this.group = group;
    }

    public static Caller anonymous() {
        return ANONYMOUS;
    }

    public static Caller signedIn(Account account, String token) {
        return new Caller(account, token, null);
    }

    public static Caller inGroup(Account account, String token, GroupId group) {
        return new Caller(account, token, group);
    }

    public Account account() {
        return require(account, "an account");
    }

    public String token() {
        return require(token, "a token");
    }

    public GroupId group() {
        return require(group, "a group");
    }

    public Credentials credentials() {
        return new Credentials(token(), group());
    }

    /** Asking for something the route did not demand is a programming error. */
    private static <T> T require(T value, String what) {
        if (value == null) {
            throw new IllegalStateException("The route does not require " + what);
        }
        return value;
    }
}
