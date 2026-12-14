#include <WiFi.h>
#include "psa/crypto.h"
#include "mbedtls/base64.h"

const char* WIFI_NOMBRE = "HERNANDEZ";
const char* WIFI_CLAVE  = "@calcetas12";

const String CLAVE_APP = "EST2026";

const unsigned char CLAVE_AES[16] = {'E','s','t','a','c','i','o','n','a','K','e','y','2','0','2','6'};

const int PUERTO = 8080;
#define RX_UNO 16
#define TX_UNO 17

WiFiServer servidor(PUERTO);

// hasta 4 celulares conectados a la vez, cada uno con sus datos
const int MAX_APPS = 4;
WiFiClient apps[MAX_APPS];
bool appAutorizada[MAX_APPS];
unsigned long horaConexionApp[MAX_APPS];
unsigned long ultimoMensajeApp[MAX_APPS];

String bufferApp[MAX_APPS];
String bufferUno = "";

bool wifiOk = false;
unsigned long ultimoIntentoWifi = 0;

unsigned long ultimoPingUno = 0;
unsigned long ultimaRespuestaUno = 0;
bool unoConectado = true;

const int MAX_EVENTOS = 20;
String eventos[MAX_EVENTOS];
unsigned long horaEventos[MAX_EVENTOS];
int totalEventos = 0;


void setup() {
  Serial.begin(115200);
  Serial2.begin(9600, SERIAL_8N1, RX_UNO, TX_UNO);
  prepararAes();

  // 80 MHz es lo minimo con lo que funciona el Wi-Fi
  setCpuFrequencyMhz(80);
  WiFi.mode(WIFI_STA);
  WiFi.setSleep(true);          
  WiFi.setAutoReconnect(true);

  Serial.print("Conectando a ");
  Serial.println(WIFI_NOMBRE);
  WiFi.begin(WIFI_NOMBRE, WIFI_CLAVE);

  servidor.begin();
  ultimaRespuestaUno = millis();
}


void loop() {
  revisarWifi();
  atenderApp();
  atenderUno();
  revisarUno();
  delay(10);
}

void revisarWifi() {
  if (WiFi.status() == WL_CONNECTED) {
    if (!wifiOk) {
      wifiOk = true;
      Serial.print("Wi-Fi conectado. IP para poner en la app: ");
      Serial.println(WiFi.localIP());
    }
    return;
  }

  wifiOk = false;
  if (millis() - ultimoIntentoWifi >= 5000) {
    ultimoIntentoWifi = millis();
    Serial.println("Sin Wi-Fi, reintentando...");
    WiFi.disconnect();
    WiFi.begin(WIFI_NOMBRE, WIFI_CLAVE);
  }
}


byte calcularChecksum(String texto) {
  byte cs = 0;
  for (unsigned int i = 0; i < texto.length(); i++) {
    cs = cs ^ texto[i];
  }
  return cs;
}

String armarMensaje(String contenido) {
  char cs[3];
  sprintf(cs, "%02X", calcularChecksum(contenido));
  return "$" + contenido + "*" + String(cs) + "\n";
}

bool abrirMensaje(String linea, String &contenido) {
  linea.trim();
  int asterisco = linea.lastIndexOf('*');
  if (!linea.startsWith("$") || asterisco < 0) return false;

  contenido = linea.substring(1, asterisco);
  String csRecibido = linea.substring(asterisco + 1);
  byte cs = (byte) strtol(csRecibido.c_str(), NULL, 16);

  return cs == calcularChecksum(contenido);
}

psa_key_id_t llaveAes = 0;

void prepararAes() {
  psa_crypto_init();
  psa_key_attributes_t atributos = PSA_KEY_ATTRIBUTES_INIT;
  psa_set_key_type(&atributos, PSA_KEY_TYPE_AES);
  psa_set_key_bits(&atributos, 128);
  psa_set_key_usage_flags(&atributos, PSA_KEY_USAGE_ENCRYPT | PSA_KEY_USAGE_DECRYPT);
  psa_set_key_algorithm(&atributos, PSA_ALG_CBC_PKCS7);
  psa_import_key(&atributos, CLAVE_AES, 16, &llaveAes);
}

String cifrar(String texto) {
  unsigned char paquete[160];
  size_t largo;
  if (psa_cipher_encrypt(llaveAes, PSA_ALG_CBC_PKCS7, (const uint8_t*) texto.c_str(), texto.length(), paquete, sizeof(paquete), &largo) != PSA_SUCCESS) return "";

  unsigned char textoBase64[256];
  size_t largoBase64;
  mbedtls_base64_encode(textoBase64, sizeof(textoBase64), &largoBase64, paquete, largo);
  return String((char*) textoBase64);
}

bool descifrar(String texto, String &resultado) {
  unsigned char paquete[192];
  size_t largo;
  if (mbedtls_base64_decode(paquete, sizeof(paquete), &largo,
                            (const unsigned char*) texto.c_str(), texto.length()) != 0) return false;

  unsigned char salida[192];
  size_t largoSalida;
  if (psa_cipher_decrypt(llaveAes, PSA_ALG_CBC_PKCS7, paquete, largo, salida, sizeof(salida) - 1, &largoSalida) != PSA_SUCCESS) return false;

  salida[largoSalida] = 0;
  resultado = String((char*) salida);
  return true;
}

void enviarApp(int i, String contenido) {
  if (apps[i] && apps[i].connected()) {
    String linea = armarMensaje(contenido);
    linea.trim();
    apps[i].print(cifrar(linea) + "\n");
  }
}

void enviarATodas(String contenido) {
  for (int i = 0; i < MAX_APPS; i++) {
    if (appLista(i)) enviarApp(i, contenido);
  }
}

void enviarUno(String contenido) {
  Serial2.print(armarMensaje(contenido));
}

bool appLista(int i) {
  return apps[i] && apps[i].connected() && appAutorizada[i];
}

// true si hay al menos un celular conectado y autorizado
bool hayAppLista() {
  for (int i = 0; i < MAX_APPS; i++) {
    if (appLista(i)) return true;
  }
  return false;
}


void atenderApp() {
  WiFiClient nuevo = servidor.accept();
  if (nuevo) {
    int libre = -1;
    for (int i = 0; i < MAX_APPS; i++) {
      if (!apps[i] || !apps[i].connected()) {
        libre = i;
        break;
      }
    }
    if (libre == -1) {
      Serial.println("Ya hay 4 celulares conectados, rechazo el nuevo");
      nuevo.stop();
    } else {
      apps[libre] = nuevo;
      appAutorizada[libre] = false;
      bufferApp[libre] = "";
      horaConexionApp[libre] = millis();
      ultimoMensajeApp[libre] = millis();
      Serial.println("Celular " + String(libre + 1) + " conectado, esperando la clave...");
    }
  }

  // reviso cada celular por separado
  for (int i = 0; i < MAX_APPS; i++) {
    if (!apps[i] || !apps[i].connected()) {
      if (appAutorizada[i]) {
        Serial.println("El celular " + String(i + 1) + " se desconecto");
        appAutorizada[i] = false;
      }
      continue;
    }

    if (!appAutorizada[i] && millis() - horaConexionApp[i] > 5000) {
      Serial.println("No mando la clave a tiempo, lo desconecto");
      apps[i].stop();
      continue;
    }

    if (appAutorizada[i] && millis() - ultimoMensajeApp[i] > 30000) {
      Serial.println("La app no responde, la desconecto");
      apps[i].stop();
      continue;
    }

    while (apps[i].available()) {
      char c = apps[i].read();
      if (c == '\n') {
        ultimoMensajeApp[i] = millis();
        procesarApp(i, bufferApp[i]);
        bufferApp[i] = "";
      } else if (c != '\r') {
        bufferApp[i] += c;
        if (bufferApp[i].length() > 200) bufferApp[i] = "";
      }
    }
  }
}

// lista de comandos que dejo pasar al UNO
bool comandoPermitido(String c) {
  return c == "ENTRADA" || c == "SALIDA" || c == "ESTADO" || c == "CERRAR_ENTRADA" || c == "CERRAR_SALIDA" || c == "RESERVAR" || c == "CANCELAR_RESERVA";
}

// i = cual de los 4 celulares mando el mensaje
void procesarApp(int i, String linea) {
  String contenido;

  String descifrado;
  if (!descifrar(linea, descifrado)) {
    Serial.println("No se pudo desencriptar el mensaje de la app");
    apps[i].stop();
    return;
  }

  if (!abrirMensaje(descifrado, contenido)) {
    Serial.println("Mensaje de la app dañado");
    enviarApp(i, "ERR,CHECKSUM");
    return;
  }

  if (!appAutorizada[i]) {
    if (contenido == String("AUTH,") + CLAVE_APP) {
      appAutorizada[i] = true;
      Serial.println("Celular " + String(i + 1) + " autorizado");
      enviarApp(i, "AUTH_OK");
      if (!unoConectado) enviarApp(i, "UNO_OFF");
      enviarEventosGuardados(i);
    } else {
      Serial.println("Clave incorrecta, lo desconecto");
      enviarApp(i, "AUTH_ERROR");
      apps[i].stop();
    }
    return;
  }

  if (contenido == "PING") {
    enviarApp(i, "PONG");
  }
  else if (comandoPermitido(contenido)) {
    if (unoConectado) {
      enviarUno(contenido);
    } else {
      enviarApp(i, "UNO_OFF");
    }
  }
  else {
    enviarApp(i, "ERR,COMANDO");
  }
}


void atenderUno() {
  while (Serial2.available()) {
    char c = Serial2.read();
    if (c == '\n') {
      procesarUno(bufferUno);
      bufferUno = "";
    } else if (c != '\r') {
      bufferUno += c;
      if (bufferUno.length() > 60) bufferUno = "";
    }
  }
}

void procesarUno(String linea) {
  String contenido;

  if (!abrirMensaje(linea, contenido)) {
    Serial.println("Mensaje del UNO dañado, lo ignoro");
    return;
  }

  ultimaRespuestaUno = millis();

  if (!unoConectado) {
    unoConectado = true;
    Serial.println("El UNO volvio a responder");
    avisar("UNO_ON");
  }

  if (contenido == "PONG") return;

  avisar(contenido);
}

// lo que manda el UNO le llega a todos los celulares conectados
void avisar(String contenido) {
  if (hayAppLista()) {
    enviarATodas(contenido);
  } else {
    guardarEvento(contenido);
  }
}

void revisarUno() {
  if (millis() - ultimoPingUno >= 5000) {
    ultimoPingUno = millis();
    enviarUno("PING");
  }

  if (unoConectado && millis() - ultimaRespuestaUno > 15000) {
    unoConectado = false;
    Serial.println("El UNO no responde!");
    avisar("UNO_OFF");
  }
}


void guardarEvento(String contenido) {
  if (!contenido.startsWith("LOG,")) contenido = "LOG," + contenido;

  if (totalEventos == MAX_EVENTOS) {
    for (int i = 1; i < MAX_EVENTOS; i++) {
      eventos[i - 1] = eventos[i];
      horaEventos[i - 1] = horaEventos[i];
    }
    totalEventos = MAX_EVENTOS - 1;
  }

  eventos[totalEventos] = contenido;
  horaEventos[totalEventos] = millis();
  totalEventos++;
  Serial.println("Guardado para despues: " + contenido);
}

// se los mando al celular que se acaba de conectar (cual)
void enviarEventosGuardados(int cual) {
  for (int i = 0; i < totalEventos; i++) {
    unsigned long segundos = (millis() - horaEventos[i]) / 1000;
    enviarApp(cual, eventos[i] + ",hace " + String(segundos) + "s");
  }
  if (totalEventos > 0) Serial.println("Mande los eventos guardados a la app");
  totalEventos = 0;
}
