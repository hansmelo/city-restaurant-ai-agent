package com.example.restaurant.infrastructure.ai;

import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.GeoLocation;
import com.example.restaurant.domain.model.Restaurant;
import com.example.restaurant.domain.port.RestaurantVectorPort;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Seeds the Vector Database at startup with top-reviewed Google Maps restaurants across all four
 * zones (NORTH, SOUTH, EAST, WEST) so discovery works immediately offline and before live Maps
 * sync.
 */
@Component
public class RestaurantVectorSeedInitializer implements ApplicationRunner {

    private final RestaurantVectorPort vectorPort;
    private final String defaultCity;

    public RestaurantVectorSeedInitializer(
            RestaurantVectorPort vectorPort,
            @Value("${app.default-city:São Paulo}") String defaultCity) {
        this.vectorPort = vectorPort;
        this.defaultCity = defaultCity;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (vectorPort.countIndexed() == 0) {
            vectorPort.upsertRestaurants(buildSeedRestaurants(defaultCity));
        }
    }

    public static List<Restaurant> buildSeedRestaurants(String city) {
        return List.of(
                // NORTH / ZONA NORTE
                new Restaurant(
                        "sp-north-mocoto",
                        "Mocotó Bar e Restaurante",
                        city,
                        CityZone.NORTH,
                        "Brazilian Sertaneja / Nordestina",
                        4.8,
                        28450,
                        "Best Dadinhos de Tapioca and Baião de Dois in the city! Michelin Bib"
                                + " Gourmand gem.",
                        "Melhores Dadinhos de Tapioca e Baião de Dois da cidade! Joia Bib Gourmand"
                                + " Michelin.",
                        "Iconic Brazilian Northeastern restaurant in North Zone celebrated for"
                                + " artisanal dishes.",
                        "Restaurante brasileiro icônico na Zona Norte celebrado pela culinária"
                                + " sertaneja autêntica.",
                        new GeoLocation(
                                "Av. Nossa Sra. do Loreto, 1100 - Vila Medeiros, " + city,
                                -23.4926,
                                -46.5831,
                                "https://www.google.com/maps/search/?api=1&query=Mocoto+Restaurante+"
                                        + encodeCity(city))),
                new Restaurant(
                        "sp-north-lassu",
                        "Lassù Ristorante",
                        city,
                        CityZone.NORTH,
                        "Contemporary Italian / Italiano",
                        4.7,
                        4120,
                        "Rotating rooftop floor with 270-degree skyline views and unforgettable"
                                + " truffle carbonara.",
                        "Salão giratório no topo com vista panorâmica de 270 graus e carbonara"
                                + " trufado inesquecível.",
                        "Panoramic rooftop Italian fine dining in Santana, North Zone.",
                        "Alta gastronomia italiana em rooftop giratório em Santana, Zona Norte.",
                        new GeoLocation(
                                "Rua Conselheiro Saraiva, 207 - Santana, " + city,
                                -23.5023,
                                -46.6256,
                                "https://www.google.com/maps/search/?api=1&query=Lassu+Ristorante+"
                                        + encodeCity(city))),
                new Restaurant(
                        "sp-north-churrascaria-anchieta",
                        "Anchieta Grill Norte",
                        city,
                        CityZone.NORTH,
                        "Brazilian Steakhouse / Churrascaria",
                        4.6,
                        5890,
                        "Prime picanha cuts, generous salad buffet, and attentive table service.",
                        "Cortes nobres de picanha, buffet completo e atendimento impecável na"
                                + " mesa.",
                        "Traditional charcoal-fired Brazilian steakhouse in North Zone.",
                        "Churrascaria tradicional na brasa localizada na Zona Norte.",
                        new GeoLocation(
                                "Av. Braz Leme, 2145 - Santana, " + city,
                                -23.5067,
                                -46.6412,
                                "https://www.google.com/maps/search/?api=1&query=Braz+Leme+Steakhouse+"
                                        + encodeCity(city))),
                // SOUTH / ZONA SUL
                new Restaurant(
                        "sp-south-fogo-de-chao",
                        "Fogo de Chão Moema",
                        city,
                        CityZone.SOUTH,
                        "Brazilian Steakhouse / Churrascaria",
                        4.8,
                        16230,
                        "World-class Gaucho barbecue; the Costela Premium and Picanha melt in your"
                                + " mouth.",
                        "Churrasco gaúcho de nível internacional; a Costela Premium e a Picanha"
                                + " derretem na boca.",
                        "Flagship South Zone rodízio steakhouse renowned for aged prime cuts.",
                        "Churrascaria referência na Zona Sul famosa pelos cortes nobres maturados.",
                        new GeoLocation(
                                "Av. dos Bandeirantes, 538 - Vila Olímpia / Zona Sul, " + city,
                                -23.5989,
                                -46.6766,
                                "https://www.google.com/maps/search/?api=1&query=Fogo+de+Chao+Moema+"
                                        + encodeCity(city))),
                new Restaurant(
                        "sp-south-nb-seafood",
                        "Maré Alta Frutos do Mar",
                        city,
                        CityZone.SOUTH,
                        "Seafood / Frutos do Mar",
                        4.9,
                        3740,
                        "Grilled octopus with saffron risotto is a 10/10! Best Google Maps seafood"
                                + " score in South Zone.",
                        "Polvo grelhado com risoto de açafrão nota 10! Melhor avaliação de frutos"
                                + " do mar da Zona Sul.",
                        "Coastal Mediterranean & Brazilian seafood kitchen in Moema, South Zone.",
                        "Cozinha costeira mediterrânea e frutos do mar frescos em Moema, Zona Sul.",
                        new GeoLocation(
                                "Alameda Jauaperi, 1210 - Moema, " + city,
                                -23.6042,
                                -46.6658,
                                "https://www.google.com/maps/search/?api=1&query=Moema+Seafood+"
                                        + encodeCity(city))),
                new Restaurant(
                        "sp-south-izakaya-sul",
                        "Kuro Nami Sushi & Izakaya",
                        city,
                        CityZone.SOUTH,
                        "Japanese / Japonês",
                        4.7,
                        2980,
                        "Omakase sashimi flight is ultra-fresh, cozy atmosphere in Brooklin.",
                        "Omakase ultra fresco, peixes selecionados do dia e ambiente acolhedor no"
                                + " Brooklin.",
                        "Artisanal Japanese sushi bar & izakaya in South Zone.",
                        "Sushi bar artesanal e izakaya japonês na Zona Sul.",
                        new GeoLocation(
                                "Rua Padre Antônio José dos Santos, 880 - Brooklin, " + city,
                                -23.6105,
                                -46.6851,
                                "https://www.google.com/maps/search/?api=1&query=Brooklin+Sushi+"
                                        + encodeCity(city))),
                // EAST / ZONA LESTE
                new Restaurant(
                        "sp-east-coco-bambu-analia",
                        "Coco Bambu Anália Franco",
                        city,
                        CityZone.EAST,
                        "Seafood & Brazilian / Frutos do Mar",
                        4.8,
                        22190,
                        "Camarão Internacional serves three generously and tastes extraordinary!"
                                + " Top East Zone pick.",
                        "O Camarão Internacional serve muito bem e é extraordinário! Melhor escolha"
                                + " na Zona Leste.",
                        "Acclaimed seafood & regional Brazilian dining landmark in Tatuapé / Anália"
                                + " Franco, East Zone.",
                        "Referência consagrada em frutos do mar e pratos brasileiros no Anália"
                                + " Franco, Zona Leste.",
                        new GeoLocation(
                                "Rua Azevedo Soares, 2150 - Tatuapé / Anália Franco, " + city,
                                -23.5534,
                                -46.5608,
                                "https://www.google.com/maps/search/?api=1&query=Coco+Bambu+Analia+Franco+"
                                        + encodeCity(city))),
                new Restaurant(
                        "sp-east-braca-pizzeria",
                        "La Braciera Pizza Napoletana Leste",
                        city,
                        CityZone.EAST,
                        "Neapolitan Pizza & Italian / Pizzaria Italiana",
                        4.9,
                        4890,
                        "Authentic wood-fired Neapolitan dough with burrata and pistachio pesto!",
                        "Massa napolitana autêntica de fermentação longa com burrata e pesto de"
                                + " pistache!",
                        "Award-winning wood-fired Neapolitan pizzeria in Tatuapé, East Zone.",
                        "Pizzaria napolitana premiada com forno a lenha no Tatuapé, Zona Leste.",
                        new GeoLocation(
                                "Rua Serra de Japi, 1340 - Tatuapé, " + city,
                                -23.5469,
                                -46.5662,
                                "https://www.google.com/maps/search/?api=1&query=La+Braciera+Tatuape+"
                                        + encodeCity(city))),
                new Restaurant(
                        "sp-east-hospedaria",
                        "Hospedaria Mooca",
                        city,
                        CityZone.EAST,
                        "Immigrant Comfort Food / Ítalo-Brasileira",
                        4.7,
                        8640,
                        "Creamy wood-oven risotto imigrante and warm nostalgic East Zone"
                                + " hospitality.",
                        "Risoto imigrante no forno a lenha cremoso e hospitalidade acolhedora"
                                + " típica da Mooca.",
                        "Beloved East Zone kitchen honoring São Paulo's Italian-Brazilian"
                                + " heritage.",
                        "Restaurante querido da Zona Leste que celebra a tradição ítalo-paulistana"
                                + " da Mooca.",
                        new GeoLocation(
                                "Rua Borges de Figueiredo, 82 - Mooca, " + city,
                                -23.5578,
                                -46.5964,
                                "https://www.google.com/maps/search/?api=1&query=Hospedaria+Mooca+"
                                        + encodeCity(city))),
                // WEST / ZONA OESTE
                new Restaurant(
                        "sp-west-mani",
                        "Maní Manioca",
                        city,
                        CityZone.WEST,
                        "Contemporary Brazilian / Brasileira Contemporânea",
                        4.8,
                        7540,
                        "Michelin-starred creativity by Chef Helena Rizzo; roasted manioc & tucupi"
                                + " fish is sublime.",
                        "Criatividade estrelada Michelin; peixe no tucupi e mandioca assada"
                                + " sublimes.",
                        "World-renowned contemporary Brazilian restaurant in Jardim Paulistano /"
                                + " Pinheiros, West Zone.",
                        "Restaurante brasileiro contemporâneo premiado mundialmente em Pinheiros,"
                                + " Zona Oeste.",
                        new GeoLocation(
                                "Rua Joaquim Antunes, 210 - Pinheiros / Jardim Paulistano, " + city,
                                -23.5675,
                                -46.6788,
                                "https://www.google.com/maps/search/?api=1&query=Mani+Restaurante+Pinheiros+"
                                        + encodeCity(city))),
                new Restaurant(
                        "sp-west-trattoria-pinheiros",
                        "Più Ristorante Pinheiros",
                        city,
                        CityZone.WEST,
                        "Modern Italian / Italiano",
                        4.8,
                        6310,
                        "Fresh handmade gnocchi with braised lamb ragu and vibrant West Zone"
                                + " courtyard.",
                        "Nhoque artesanal fresco com ragu de cordeiro e jardim charmoso em"
                                + " Pinheiros.",
                        "Vibrant handcrafted pasta & Italian wine bar in Pinheiros, West Zone.",
                        "Casa vibrante de massas artesanais e vinhos em Pinheiros, Zona Oeste.",
                        new GeoLocation(
                                "Rua Ferreira de Araújo, 314 - Pinheiros, " + city,
                                -23.5618,
                                -46.6955,
                                "https://www.google.com/maps/search/?api=1&query=Piu+Pinheiros+"
                                        + encodeCity(city))),
                new Restaurant(
                        "sp-west-verde-vivo",
                        "Verde Vivo Botânico",
                        city,
                        CityZone.WEST,
                        "Plant-Based & Organic / Vegano & Orgânico",
                        4.7,
                        2410,
                        "Mushroom moqueca with dendê and coconut rice surprised even carnivores!",
                        "Moqueca de cogumelos com arroz de coco surpreendeu até quem não é vegano!",
                        "Creative plant-based Brazilian bistro in Vila Madalena, West Zone.",
                        "Bistrô brasileiro criativo à base de plantas na Vila Madalena, Zona"
                                + " Oeste.",
                        new GeoLocation(
                                "Rua Harmonia, 455 - Vila Madalena, " + city,
                                -23.5547,
                                -46.6914,
                                "https://www.google.com/maps/search/?api=1&query=Vila+Madalena+Vegan+"
                                        + encodeCity(city))));
    }

    private static String encodeCity(String city) {
        return city == null ? "Sao+Paulo" : city.trim().replace(' ', '+');
    }
}
