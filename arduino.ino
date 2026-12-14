#include <Servo.h>
#include <SoftwareSerial.h>

SoftwareSerial esp(2, 4);

int rojo = 3, verde = 5, azul = 6; 
int trig = 9, echo = 10;
int infrarrojo = 8;
int pinEntrada = 11, pinSalida = 12;

Servo barreraEntrada;
Servo barreraSalida;

const int BRILLO = 120;                      
const unsigned long TIEMPO_ABIERTA = 25000; 
const unsigned long TIEMPO_RESERVA = 300000;
const unsigned long CADA_MEDICION = 500;  
const unsigned long SIN_ESP = 15000; 
bool ocupado = false;
bool reservado = false;
bool entradaAbierta = false;
bool salidaAbierta = false;
bool modoSeguro = false;

unsigned long horaEntrada = 0, horaSalida = 0, horaReserva = 0;
unsigned long ultimaMedicion = 0, ultimoMensajeEsp = 0;

String bufferEsp = "";

// lo que paso sin comunicacion
char pendientes[10];
int totalPendientes = 0;


void setup() {
  Serial.begin(9600);
  esp.begin(9600);

  pinMode(rojo, OUTPUT);
  pinMode(verde, OUTPUT);
  pinMode(azul, OUTPUT);
  pinMode(trig, OUTPUT);
  pinMode(echo, INPUT);
  pinMode(infrarrojo, INPUT);

  // las barreras parten cerradas
  moverServo(barreraEntrada, pinEntrada, 0);
  moverServo(barreraSalida, pinSalida, 0);

  ultimoMensajeEsp = millis();
  Serial.println("UNO listo");
}


void loop() {
  leerEsp();

  if (millis() - ultimaMedicion >= CADA_MEDICION) {
    ultimaMedicion = millis();
    medirLugar();
  }

  // cierre automatico de las barreras
  if (entradaAbierta && millis() - horaEntrada >= TIEMPO_ABIERTA) cerrarEntrada();
  if (salidaAbierta && millis() - horaSalida >= TIEMPO_ABIERTA) cerrarSalida();

  // si pasaron los 5 min y no llego nadie, la reserva se cancela
  if (reservado && millis() - horaReserva >= TIEMPO_RESERVA) {
    reservado = false;
    enviar("RESERVA,VENCIDA");
  }

  revisarComunicacion();
  actualizarLed();
}


void medirLugar() {
  digitalWrite(trig, LOW);
  delayMicroseconds(2);
  digitalWrite(trig, HIGH);
  delayMicroseconds(10);
  digitalWrite(trig, LOW);

  long duracion = pulseIn(echo, HIGH, 30000);
  float distancia = duracion * 0.0343 / 2;
  bool detectaIR = (digitalRead(infrarrojo) == LOW);

  bool ahoraOcupado = (distancia > 0 && distancia <= 5 && detectaIR);

  if (ahoraOcupado == ocupado) return;
  ocupado = ahoraOcupado;

  if (ocupado && reservado) {
    reservado = false;
    enviar("RESERVA,CUMPLIDA");
  }

  if (modoSeguro) guardarPendiente(ocupado ? 'O' : 'L');
  else enviarEstado();
}


void moverServo(Servo &servo, int pin, int angulo) {
  servo.attach(pin);
  servo.write(angulo);
  delay(400);
  servo.detach();
}

void abrirEntrada() {
  moverServo(barreraEntrada, pinEntrada, 90);
  entradaAbierta = true;
  horaEntrada = millis();
}

void cerrarEntrada() {
  moverServo(barreraEntrada, pinEntrada, 0);
  entradaAbierta = false;
  enviar("CERRADA,ENTRADA");
  enviarEstado();
}

void abrirSalida() {
  moverServo(barreraSalida, pinSalida, 90);
  salidaAbierta = true;
  horaSalida = millis();
}

void cerrarSalida() {
  moverServo(barreraSalida, pinSalida, 0);
  salidaAbierta = false;
  enviar("CERRADA,SALIDA");
  enviarEstado();
}


void actualizarLed() {
  int r = 0, g = 0;
  if (ocupado) r = BRILLO;
  else if (reservado) { r = BRILLO; g = BRILLO / 2; }
  else g = BRILLO;

  analogWrite(rojo, r);
  analogWrite(verde, g);
  analogWrite(azul, 0);
}


byte calcularChecksum(String texto) {
  byte cs = 0;
  for (unsigned int i = 0; i < texto.length(); i++) cs = cs ^ texto[i];
  return cs;
}

void enviar(String contenido) {
  String cs = String(calcularChecksum(contenido), HEX);
  cs.toUpperCase();
  if (cs.length() < 2) cs = "0" + cs;
  esp.print("$" + contenido + "*" + cs + "\n");
  Serial.println("Envio: " + contenido);
}

bool abrirMensaje(String linea, String &contenido) {
  linea.trim();
  int asterisco = linea.lastIndexOf('*');
  if (!linea.startsWith("$") || asterisco < 0) return false;

  contenido = linea.substring(1, asterisco);
  byte cs = (byte) strtol(linea.substring(asterisco + 1).c_str(), NULL, 16);
  return cs == calcularChecksum(contenido);
}

void leerEsp() {
  while (esp.available()) {
    char c = esp.read();
    if (c == '\n') {
      procesarMensaje(bufferEsp);
      bufferEsp = "";
    } else if (c != '\r') {
      bufferEsp += c;
      if (bufferEsp.length() > 60) bufferEsp = "";
    }
  }
}

void procesarMensaje(String linea) {
  String contenido;
  if (!abrirMensaje(linea, contenido)) {
    enviar("ERR,CHECKSUM");
    return;
  }

  Serial.println("Recibo: " + contenido);
  ultimoMensajeEsp = millis();

  // volvio la conexion ESP32 mando lo que guarde
  if (modoSeguro) {
    modoSeguro = false;
    enviarPendientes();
    enviarEstado();
  }

  if (contenido == "PING") enviar("PONG");
  else if (contenido == "ESTADO") enviarEstado();
  else if (contenido == "ENTRADA") { abrirEntrada(); enviar("OK,ENTRADA"); enviarEstado(); }
  else if (contenido == "SALIDA") { abrirSalida(); enviar("OK,SALIDA"); enviarEstado(); }
  else if (contenido == "CERRAR_ENTRADA") { if (entradaAbierta) cerrarEntrada(); }
  else if (contenido == "CERRAR_SALIDA") { if (salidaAbierta) cerrarSalida(); }
  else if (contenido == "RESERVAR") {
    if (ocupado) enviar("ERR,OCUPADO");
    else { reservado = true; horaReserva = millis(); enviar("RESERVA,ACTIVA"); }
  }
  else if (contenido == "CANCELAR_RESERVA") { reservado = false; enviar("RESERVA,CANCELADA"); }
  else enviar("ERR,COMANDO");
}

void enviarEstado() {
  String lugar = ocupado ? "OCUPADO" : "LIBRE";
  String entrada = entradaAbierta ? "ABIERTA" : "CERRADA";
  String salida = salidaAbierta ? "ABIERTA" : "CERRADA";
  enviar("EST," + lugar + "," + entrada + "," + salida);
}



void revisarComunicacion() {
  if (!modoSeguro && millis() - ultimoMensajeEsp > SIN_ESP) {
    modoSeguro = true;
    Serial.println("Sin ESP32 -> MODO SEGURO");
    if (entradaAbierta) cerrarEntrada();
    if (salidaAbierta) cerrarSalida();
  }
}

void guardarPendiente(char evento) {
  if (totalPendientes == 10) {
    for (int i = 1; i < 10; i++) pendientes[i - 1] = pendientes[i];
    totalPendientes = 9;
  }
  pendientes[totalPendientes++] = evento;
}

void enviarPendientes() {
  for (int i = 0; i < totalPendientes; i++) {
    enviar(pendientes[i] == 'O' ? "LOG,OCUPADO" : "LOG,LIBRE");
  }
  totalPendientes = 0;
}
