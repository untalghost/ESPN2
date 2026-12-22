# Reglas del Proyecto (ESPN Fútbol TV)

## Publicación automática en GitHub después de cada modificación de código
- **Obligatorio**: Cada vez que modifiques código fuente o configuración en este repositorio, al finalizar las ediciones debes:
  1. Verificar que los tests unitarios (`:app:testDebugUnitTest`) y la compilación (`:app:assembleDebug`) pasen sin errores.
  2. Ejecutar `git add -A`, crear un `git commit` descriptivo con los cambios realizados y hacer `git push origin master` automáticamente (salvo que el usuario indique explícitamente que no se suba).
  3. Confirmar en la respuesta final el hash del commit subido a `https://github.com/untalghost/ESPN2`.
- Nunca incluyas credenciales privadas, keystores locales, `local.properties` ni carpetas de compilación (`build/`, `.gradle/`).
