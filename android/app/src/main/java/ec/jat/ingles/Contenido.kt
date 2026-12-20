package ec.jat.ingles

/**
 * Todo el contenido viene dentro de la app (no gasta internet ni Gemini).
 * Formato compacto de texto para que el código sea liviano:
 *   P|título|para qué sirve
 *   M|bloque en inglés|qué significa
 *   B|situación en español|frase en inglés|otras respuestas válidas;separadas;así
 *   D|pregunta en español|respuesta correcta|incorrecta|incorrecta
 *   L|línea del diálogo (escrita como hablan los nativos)
 */
object Contenido {

    data class Frase(val id: String, val molde: String, val sentido: String, val es: String, val en: String, val alt: List<String>) {
        val validas get() = listOf(en) + alt
    }
    data class Dialogo(val pregunta: String, val opciones: List<String>, val lineas: List<String>) // opciones[0] = correcta
    data class Peldano(val titulo: String, val para: String, val frases: List<Frase>, val dialogos: List<Dialogo>)
    data class Palabra(val en: String, val emoji: String, val es: String, val tip: String)

    private const val TEXTO = """
P|Saludar y presentarte|Saludar, decir quién eres y despedirte
M|How's it going?|¿Cómo va? (saludo relajado)
B|Saluda a un amigo de forma relajada|Hey, how's it going?|how's it going;hi how's it going;hey how are you doing
B|Pregúntale qué hay de nuevo|What's up?|what's new;hey what's up
B|Dile que hace tiempo no lo ves|Long time no see!|it's been a long time;long time no see man
M|I'm…|Soy… / Estoy…
B|Di tu nombre|I'm Jorge.|my name is Jorge;hi I'm Jorge
B|Di que eres de Ecuador|I'm from Ecuador.|I am from Ecuador
B|Di que estás cansado, pero bien|I'm tired, but I'm good.|I'm tired but good;I'm tired but I'm fine
M|Nice to…|Gusto en…
B|Dile que es un gusto conocerlo|Nice to meet you.|nice meeting you;pleased to meet you;it's nice to meet you
B|Despídete: dile que fue un gusto hablar|It was nice talking to you.|nice talking to you;it was good talking to you
B|Dile que se ven luego|See you later!|see you;catch you later;see ya later
D|¿Cómo está la segunda persona?|Bien, pero algo cansada|Enferma y triste|Muy emocionada por un viaje
L|Hey! Long time no see. How ya doing?
L|I'm good, kinda tired though. You?
L|Same. Gotta get back to work, but nice seeing ya!
D|¿Dónde trabaja Mark?|En facturación|En la bodega|En ventas
L|Hi, I'm Mark. I'm the new guy in billing.
L|Oh, hi! I'm Jorge. Nice to meet you.
L|Nice to meet you too. Lemme know if ya need anything.

P|Pedir y ofrecer ayuda|Pedir que te ayuden, que repitan o que hablen despacio
M|Can you…?|¿Puedes…?
B|Pide ayuda con algo|Can you help me with this?|could you help me with this;can you help me
B|Pide que repita lo que dijo|Can you say that again?|could you repeat that;can you repeat that;could you say that again
B|Pide que hable más despacio|Can you speak more slowly?|can you speak slower;could you speak more slowly;could you speak slower
M|I need…|Necesito…
B|Di que necesitas un minuto|I need a minute.|give me a minute;I need a second
B|Di que necesitas ayuda|I need some help.|I need help
B|Di que necesitas revisar algo|I need to check something.|let me check something;lemme check
M|Do you want me to…?|¿Quieres que yo…?
B|Ofrécele ayuda|Do you want me to help you?|want me to help you;do you need help;do you want some help
B|Ofrece llamarlo más tarde|Do you want me to call you later?|want me to call you later;should I call you later
B|Dile "no te preocupes"|No worries.|don't worry;no problem;don't worry about it
D|¿Dónde quiere poner la caja?|Junto a la puerta|En el carro|Encima de la mesa
L|Excuse me, can ya help me with this box? It's kinda heavy.
L|Sure, no worries. Where do ya want it?
L|Over there, by the door. Thanks a lot!
D|¿A qué hora es la reunión?|A las tres|A las dos|A las doce
L|Sorry, can you say that again? I didn't get it.
L|No problem. I said the meeting's at three, not at two.
L|Oh, got it. Thanks!

P|Tu trabajo|Hablar de tu trabajo en facturación y logística
M|I work in…|Trabajo en…
B|Di que trabajas en facturación|I work in billing.|I work in invoicing;I'm in billing
B|Di que trabajas para una empresa de tecnología|I work for a tech company.|I work at a tech company;I work for a technology company
B|Di que manejas la logística|I handle the logistics.|I'm in charge of logistics;I manage the logistics;I handle logistics
M|I have to…|Tengo que…
B|Di que tienes que enviar unas facturas|I have to send some invoices.|I gotta send some invoices;I need to send some invoices;I have to send the invoices
B|Di que tienes que revisar la mercadería|I have to check the merchandise.|I need to check the merchandise;I have to check the goods
B|Di que tienes una reunión|I have a meeting.|I've got a meeting;I got a meeting
M|It's ready…|Está listo…
B|Di que el pedido está listo|The order is ready.|the order's ready;your order is ready
B|Di que el camión llegó tarde|The truck was late.|the truck came late;the truck arrived late
B|Di que lo envías hoy|I'll send it today.|I will send it today;I'm gonna send it today
D|¿Cuándo está más ocupado?|A fin de mes|Los lunes|En vacaciones
L|So, what do ya do?
L|I work in billing, and I handle the logistics.
L|Sounds busy!
L|Yeah, it's kinda crazy at the end of the month.
D|¿Por qué no está listo el pedido?|El camión llegó tarde|Faltó dinero|Se perdió la factura
L|Is the order ready?
L|Not yet. The truck was late, so I'm gonna send it tomorrow.
L|Okay, just lemme know.

P|Planes y futuro|Decir lo que vas a hacer, invitar y quedar
M|I'm gonna…|Voy a…
B|Di que vas a llamar a tu esposa|I'm gonna call my wife.|I'm going to call my wife
B|Di que vas a ir al gimnasio|I'm gonna go to the gym.|I'm going to the gym;I'm going to go to the gym
B|Di que vas a estudiar esta noche|I'm gonna study tonight.|I'm going to study tonight
M|Are you free…?|¿Estás libre…?
B|Pregúntale si está libre mañana|Are you free tomorrow?|are you busy tomorrow
B|Pregúntale qué hace este fin de semana|What are you up to this weekend?|what are you doing this weekend;any plans for the weekend
B|Dile que no puedes ir|I can't make it.|I can't go;I won't make it
M|Let's…|Vamos a… (para invitar)
B|Invítalo a tomar un café|Let's grab a coffee.|let's get a coffee;let's have a coffee;wanna grab a coffee
B|Propón verse a las cinco|Let's meet at five.|let's meet at five o'clock
B|Dile que depende|It depends.|that depends
D|¿Qué va a hacer la segunda persona el fin de semana?|Llevar a sus hijos al parque|Ir al gimnasio|Trabajar
L|What are ya up to this weekend?
L|I'm gonna take my kids to the park. You?
L|Nothing much. Wanna grab a coffee on Sunday?
L|Sure, let's meet at five.
D|¿Por qué no puede mañana?|Tiene una reunión|Está enfermo|Va a viajar
L|Are you free tomorrow?
L|Sorry, I can't make it. I've got a meeting.
L|No worries, maybe next week.

P|Contar lo que pasó|Hablar del pasado: a dónde fuiste y qué pasó
M|I went…|Fui…
B|Di que fuiste a Cuenca el fin de semana pasado|I went to Cuenca last weekend.|last weekend I went to Cuenca
B|Di que fuiste a la playa|I went to the beach.|we went to the beach
B|Di que fuiste al doctor|I went to the doctor.|I went to the doctor's
M|I was…|Estaba… / Fue…
B|Di que estabas muy cansado|I was really tired.|I was very tired;I was so tired
B|Di que el tráfico estuvo terrible|The traffic was terrible.|traffic was terrible;the traffic was really bad
B|Di que fue divertido|It was fun.|it was a lot of fun;it was really fun
M|I didn't…|No… (en pasado)
B|Di que no dormiste bien|I didn't sleep well.|I did not sleep well;I didn't sleep good
B|Di que no viste el mensaje|I didn't see the message.|I didn't see your message
B|Di que olvidaste tu celular|I forgot my phone.|I left my phone;I forgot my cell phone
D|¿Qué fue lo malo del viaje?|El tráfico|La comida|El clima frío
L|How was your weekend?
L|Pretty good. I went to the beach with my family.
L|Nice! Was it hot?
L|Yeah, super hot. But the traffic was terrible.
D|¿Por qué no vio el mensaje?|Olvidó el celular en casa|Estaba durmiendo|Se le acabó la batería
L|Hey, did ya get my message?
L|Sorry, I didn't see it. I forgot my phone at home.
L|Oh, okay. No big deal.

P|Opinar y conversar|Dar tu opinión, estar de acuerdo o no, y explicar por qué
M|I think…|Creo que…
B|Di que crees que es buena idea|I think it's a good idea.|I think that's a good idea;I think it is a good idea
B|Di que no lo crees|I don't think so.|I do not think so
B|Dile que estás de acuerdo con él|I agree with you.|I agree;I totally agree
M|That makes sense|Tiene sentido
B|Di que tiene sentido|That makes sense.|it makes sense;makes sense
B|Dile que tiene un buen punto|You have a point.|you've got a point;good point;that's a good point
B|Di que no estás seguro|I'm not sure.|I'm not really sure;I'm not so sure
M|…because…|…porque…
B|Di que te gusta porque es fácil|I like it because it's easy.|I like it because it is easy
B|Di que prefieres el carro porque es más rápido|I prefer the car because it's faster.|I prefer the car because it is faster
B|Dile "depende de ti"|It's up to you.|it is up to you;up to you
D|¿Qué piensa la segunda persona de la app?|Es buena idea porque es más rápida|Es muy cara|No sirve para nada
L|Should we use the new app at work?
L|I think it's a good idea. It's way faster.
L|I'm not sure. It's kinda hard to learn.
L|You have a point, but it's worth it.
D|¿Quién decide la comida al final?|La primera persona|Nadie|Un amigo por teléfono
L|Wanna eat pizza or chicken?
L|I dunno. It's up to you.
L|Okay, pizza then!
"""

    private const val PARES = """
bee|🐝|abeja|"bii": i larga, sonriendo, SIN r al final
beer|🍺|cerveza|"bíer": empieza con i y termina con una r suave
bear|🐻|oso|"ber": e abierta como en "perro", y r al final

ship|🚢|barco|"ship": i cortita y relajada, casi una e
sheep|🐑|oveja|"shiip": i larga, estirando la sonrisa

live|🏠|vivir|"liv": i cortita y relajada
leave|🚪|irse|"liiv": i larga, sonriendo

full|🍽️|lleno|"ful": u cortita, labios relajados
fool|🤡|tonto|"fuul": u larga, labios como para silbar

bed|🛏️|cama|"bed": e normal, como en español
bad|👎|malo|"baad": abre mucho la boca, entre a y e

think|🤔|pensar|"think": la lengua sale un poquito entre los dientes
sink|🚰|lavabo|"sink": s normal, la lengua adentro

hat|🎩|sombrero|"jat": boca muy abierta, entre a y e
hot|🔥|caliente|"jot": a redonda, como bostezando

walk|🚶|caminar|"wok": o redonda, sin r
work|💼|trabajar|"werk": suena como "uerk", con r
"""

    val peldanos: List<Peldano> by lazy { leer() }
    val pares: List<List<Palabra>> by lazy {
        PARES.trim().split(Regex("\\n\\s*\\n")).map { g ->
            g.lines().filter { it.isNotBlank() }.map {
                val c = it.trim().split('|')
                Palabra(c[0], c[1], c[2], c[3])
            }
        }
    }

    private fun leer(): List<Peldano> {
        val r = ArrayList<Peldano>()
        var titulo = ""; var para = ""
        var frases = ArrayList<Frase>(); var dialogos = ArrayList<Dialogo>()
        var molde = ""; var sentido = ""
        var dlg: Triple<String, List<String>, ArrayList<String>>? = null
        fun cerrarDialogo() { dlg?.let { dialogos.add(Dialogo(it.first, it.second, it.third)) }; dlg = null }
        fun cerrarPeldano() {
            cerrarDialogo()
            if (titulo.isNotEmpty()) r.add(Peldano(titulo, para, frases, dialogos))
            frases = ArrayList(); dialogos = ArrayList()
        }
        for (l in TEXTO.lines()) {
            val c = l.trim().split('|')
            when (c[0]) {
                "P" -> { cerrarPeldano(); titulo = c[1]; para = c[2] }
                "M" -> { molde = c[1]; sentido = c[2] }
                "B" -> frases.add(Frase("b${r.size}.${frases.size}", molde, sentido, c[1], c[2],
                    c.getOrElse(3) { "" }.split(';').filter { it.isNotBlank() }))
                "D" -> { cerrarDialogo(); dlg = Triple(c[1], c.drop(2), ArrayList()) }
                "L" -> dlg?.third?.add(l.trim().substring(2))
            }
        }
        cerrarPeldano()
        return r
    }

    fun frase(id: String): Frase? = peldanos.asSequence().flatMap { it.frases }.firstOrNull { it.id == id }
    fun grupoDe(palabra: String): List<Palabra>? = pares.firstOrNull { g -> g.any { it.en == palabra } }
}
