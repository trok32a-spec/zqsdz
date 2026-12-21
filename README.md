# BiomeGems
Plugin Paper 26.2 : chaque joueur possede une gemme liee a un biome.

Compiler : `mvn clean package` (JDK 25 + Maven 3.9+) -> `target/BiomeGems.jar`
Installer : copier le jar dans `plugins/` puis redemarrer le serveur.

Commandes : /gem list, /gem give <joueur> <type> [energie], /gem 1, /gem 2
Utilisation : gemme en main secondaire = passif ; clic droit = pouvoir 1 ; sneak + clic droit = pouvoir 2.

Resource pack : voir BiomeGemsPack.zip (textures des gemmes, Minecraft 26.2).
Le plugin attribue a chaque gemme le modele `biomegems:<type>` (ou `biomegems:broken` a 0 energie).
