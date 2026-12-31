People who compile it themselves get no support whatsoever. Support is only available to verified buyers. See below on how to buy an official copy.

# AngelChest

Download Links (SpigotMC):

- [Plus version](https://www.spigotmc.org/resources/angelchestplus.88214/) with tons of extra features and exclusive
  Discord support
- [Free version](https://www.spigotmc.org/resources/angelchest-free.60383/) that only gets bugfixes
- [My other plugins](https://www.spigotmc.org/resources/authors/mfnalex.175238/)

## How to compile

Use JDK 25 and Maven. The build uses the published Spigot API; a locally built
Spigot server jar is not required.

```sh
mvn clean package           # Build premium and free jars
mvn clean package -Ppremium # Build only premium
mvn clean package -Pfree    # Build only free
mvn test -Ppremium          # Run regression tests
```

The jars are written to `target/AngelChest-14.0.0-RC5-premium.jar` and
`target/AngelChest-14.0.0-RC5-free.jar`. Dependencies are downloaded on the first
build, including plugin APIs from their configured repositories.

## Discord

[![Join my Discord](https://api.jeff-media.de/img/discord1.png)](https://discord.jeff-media.de)

## API documentation

Information about the API can be found [HERE](https://github.com/JEFF-Media-GbR/AngelChestAPI)
