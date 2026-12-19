package com.inventory.identity.http;

import com.inventory.common.http.Access;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Request;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;
import com.inventory.identity.application.Accounts;
import java.io.IOException;

public final class AuthController implements HttpModule {

    private final Accounts accounts;

    public AuthController(Accounts accounts) {
        this.accounts = accounts;
    }

    @Override
    public void register(Router router) {
        router.post("/api/v1/auth/signup", Access.PUBLIC, this::signUp)
                .post("/api/v1/auth/login", Access.PUBLIC, this::signIn)
                .post("/api/v1/auth/logout", Access.ACCOUNT, request -> {
                    accounts.signOut(request.caller().token());
                    return Response.noContent();
                })
                .get("/api/v1/auth/session", Access.ACCOUNT,
                        request -> Response.ok(SessionResponse.from(accounts.session(request.caller().token()))))
                .put("/api/v1/account", Access.ACCOUNT, this::rename)
                .put("/api/v1/account/password", Access.ACCOUNT, this::changePassword);
    }

    private Response signUp(Request request) throws IOException {
        Bodies.SignUp body = request.body(Bodies.SignUp.class);
        return Response.created("/api/v1/auth/session", SessionResponse.from(
                accounts.signUp(body.username(), body.displayName(), body.password())));
    }

    private Response signIn(Request request) throws IOException {
        Bodies.SignIn body = request.body(Bodies.SignIn.class);
        return Response.ok(SessionResponse.from(accounts.signIn(body.username(), body.password())));
    }

    private Response rename(Request request) throws IOException {
        Bodies.Profile body = request.body(Bodies.Profile.class);
        return Response.ok(SessionResponse.from(accounts.rename(
                request.caller().account(), request.caller().token(), body.displayName())));
    }

    private Response changePassword(Request request) throws IOException {
        Bodies.PasswordChange body = request.body(Bodies.PasswordChange.class);
        accounts.changePassword(request.caller().account(), request.caller().token(),
                body.currentPassword(), body.newPassword());
        return Response.noContent();
    }
}
