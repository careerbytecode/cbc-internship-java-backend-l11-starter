FROM eclipse-temurin:21-jdk
WORKDIR /app
COPY . .
RUN javac --release 17 -encoding UTF-8 -d build app/*.java
ENV PORT=8000
EXPOSE 8000
RUN useradd -m app && mkdir -p data && chown -R app data
USER app
CMD ["java", "-cp", "build", "Serve"]
