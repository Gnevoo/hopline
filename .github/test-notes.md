## Hopline 1.3.5 alpha

**This is a test version.** It is Hopline 1.3.4 with the mod downloads back, done in a simpler way.

- **Mod downloads are back.** If a friend does not have your mods, Hopline shows them what is missing and, if they agree, installs it. The last change can be undone.
- **You decide whether to share your mod list.** It is off by default: "Share my mod list", in Hopline's settings.
- **Changed since 1.3.3: only from Modrinth.** Files are downloaded through Modrinth's API. Mods that are not there are only listed; files from a PermaLAN world's cloud are no longer used.
- **Changed since 1.3.3: no other program is started.** The game itself changes the mods folder while it closes.
- **New since 1.3.5-alpha.1: on Windows you no longer delete the old files.** When a mod changes version, Hopline writes the new version over the old file, which keeps its name. A copy of the old one stays in `hopline/mods/replaced` for the undo. Only if you undo a change that added a mod do you have to delete that file, and Hopline tells you which.

---

**Esta es una versión de prueba.** Es Hopline 1.3.4 con la descarga de mods, hecha de una forma más sencilla.

- **Vuelve la descarga de mods.** Si un amigo no tiene tus mods, Hopline le enseña los que le faltan y, si acepta, los instala. Se puede deshacer el último cambio.
- **Tú decides si compartes tu lista de mods.** Viene desactivado: «Compartir mi lista de mods», en los ajustes de Hopline.
- **Cambia desde la 1.3.3: solo desde Modrinth.** Los archivos se descargan con la API de Modrinth. Los mods que no están ahí solo aparecen en la lista; ya no se usan los de la nube de un mundo de PermaLAN.
- **Cambia desde la 1.3.3: no se abre ningún otro programa.** El propio juego cambia la carpeta mods mientras se cierra.
- **Nuevo desde la 1.3.5-alpha.1: en Windows ya no tienes que borrar los archivos antiguos.** Si un mod cambia de versión, Hopline escribe la nueva encima del archivo antiguo, que conserva su nombre. Queda una copia del antiguo en `hopline/mods/replaced` para poder deshacer. Solo si deshaces un cambio que añadió un mod tienes que borrar ese archivo, y Hopline te dice cuál.
