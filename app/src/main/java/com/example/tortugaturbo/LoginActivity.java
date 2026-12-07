package com.example.tortugaturbo;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

public class LoginActivity extends AppCompatActivity {

    private EditText campoEmail;
    private EditText campoPassword;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;
    private Button botonIngresar;
    private Button botonGoogle;
    private TextView linkRegistro;
    private ProgressBar progreso;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_login);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        campoEmail = findViewById(R.id.campoEmail);
        campoPassword = findViewById(R.id.campoPassword);
        botonIngresar = findViewById(R.id.botonIngresar);
        botonGoogle = findViewById(R.id.botonGoogle);
        linkRegistro = findViewById(R.id.linkRegistro);
        progreso = findViewById(R.id.progreso);

        botonIngresar.setOnClickListener(v -> ingresar());
        botonGoogle.setOnClickListener(v -> ingresarConGoogle());
        linkRegistro.setOnClickListener(v -> startActivity(new Intent(this, RegistroActivity.class)));

        FirebaseUser actual = FirebaseAuth.getInstance().getCurrentUser();
        if (actual != null) {
            cargarPerfil(actual.getUid());
        }
    }

    private void ocupado(boolean ocupado) {
        botonIngresar.setEnabled(!ocupado);
        botonGoogle.setEnabled(!ocupado);
        progreso.setVisibility(ocupado ? View.VISIBLE : View.GONE);
    }

    private void ingresar() {
        String email = campoEmail.getText().toString().trim().toLowerCase();
        String password = campoPassword.getText().toString();
        tilEmail.setError(null);
        tilPassword.setError(null);
        if (email.isEmpty()) {
            tilEmail.setError(getString(R.string.error_email_invalido));
            campoEmail.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            tilPassword.setError(getString(R.string.error_login));
            campoPassword.requestFocus();
            return;
        }
        ocupado(true);
        FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(r -> cargarPerfil(r.getUser().getUid()))
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    ocupado(false);
                    mostrarError(e);
                });
    }

    static String[] separarNombre(String displayName) {
        String limpio = displayName == null ? "" : displayName.trim();
        if (limpio.isEmpty()) {
            return new String[]{"", ""};
        }
        String[] partes = limpio.split("\\s+", 2);
        return new String[]{partes[0], partes.length > 1 ? partes[1] : ""};
    }

    static GetCredentialRequest pedidoGoogle(Context c) {
        return new GetCredentialRequest.Builder()
                .addCredentialOption(new GetSignInWithGoogleOption.Builder(c.getString(R.string.default_web_client_id)).build())
                .build();
    }

    static String idTokenGoogle(Credential cred) {
        if (cred instanceof CustomCredential
                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(cred.getType())) {
            return GoogleIdTokenCredential.createFrom(cred.getData()).getIdToken();
        }
        return null;
    }

    private void ingresarConGoogle() {
        ocupado(true);
        CredentialManager.create(this).getCredentialAsync(this, pedidoGoogle(this), null, ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse respuesta) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        String idToken = idTokenGoogle(respuesta.getCredential());
                        if (idToken == null) {
                            falloGoogle();
                            return;
                        }
                        autenticarConGoogle(idToken);
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (e instanceof GetCredentialCancellationException) {
                            ocupado(false);
                        } else {
                            falloGoogle();
                        }
                    }
                });
    }

    private void falloGoogle() {
        ocupado(false);
        Toast.makeText(this, getString(R.string.error_google), Toast.LENGTH_LONG).show();
    }

    private void autenticarConGoogle(String idToken) {
        FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                .addOnSuccessListener(r -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    asegurarPerfil(r.getUser());
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    ocupado(false);
                    Toast.makeText(this, UsuariosFirestore.mensajeError(this, e), Toast.LENGTH_LONG).show();
                });
    }

    private void asegurarPerfil(FirebaseUser user) {
        UsuariosFirestore.obtener(user.getUid(), new Resultado<Usuario>() {
            @Override
            public void ok(Usuario existente) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (existente != null) {
                    cargarPerfil(user.getUid());
                } else {
                    crearPerfilGoogle(user);
                }
            }

            @Override
            public void error(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                rechazarGoogle(e);
            }
        });
    }

    private void crearPerfilGoogle(FirebaseUser user) {
        String[] nombre = separarNombre(user.getDisplayName());
        Usuario u = new Usuario();
        u.setUid(user.getUid());
        u.setNombre(nombre[0]);
        u.setApellido(nombre[1]);
        u.setEmail(user.getEmail() == null ? "" : user.getEmail().toLowerCase());
        u.setTelefono("");
        u.setRol(Usuario.ROL_CLIENTE);
        u.setActivo(true);
        UsuariosFirestore.crearPerfil(u, new Resultado<Void>() {
            @Override
            public void ok(Void v) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                cargarPerfil(user.getUid());
            }

            @Override
            public void error(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    FirebaseAuth.getInstance().signOut();
                    return;
                }
                rechazarGoogle(e);
            }
        });
    }

    private void rechazarGoogle(Exception e) {
        FirebaseAuth.getInstance().signOut();
        ocupado(false);
        Toast.makeText(this, UsuariosFirestore.mensajeError(this, e), Toast.LENGTH_LONG).show();
    }

    private void mostrarError(Exception e) {
        String mensaje = UsuariosFirestore.mensajeError(this, e);
        if (mensaje.equals(getString(R.string.error_login))) {
            tilPassword.setError(mensaje);
            campoPassword.requestFocus();
        } else {
            Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
        }
    }

    private void cargarPerfil(String uid) {
        ocupado(true);
        UsuariosFirestore.obtener(uid, new Resultado<Usuario>() {
            @Override
            public void ok(Usuario u) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (u == null) {
                    borrarHuerfano();
                } else if (!u.isActivo()) {
                    rechazar(R.string.error_cuenta_desactivada);
                } else {
                    Sesion.iniciar(LoginActivity.this, u);
                    Intent i = new Intent(LoginActivity.this, HomeActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    i.putExtra("ENVIO_ID", getIntent().getStringExtra("ENVIO_ID"));
                    startActivity(i);
                }
            }

            @Override
            public void error(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                ocupado(false);
                mostrarError(e);
            }
        });
    }

    private void rechazar(int mensaje) {
        FirebaseAuth.getInstance().signOut();
        ocupado(false);
        Toast.makeText(this, getString(mensaje), Toast.LENGTH_LONG).show();
    }

    private void borrarHuerfano() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            rechazar(R.string.error_generico);
            return;
        }
        user.delete().addOnCompleteListener(t -> {
            if (isFinishing() || isDestroyed()) {
                FirebaseAuth.getInstance().signOut();
                return;
            }
            rechazar(R.string.error_generico);
        });
    }
}
