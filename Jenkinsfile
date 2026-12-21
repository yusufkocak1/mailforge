// MailForge deploy. Triggered manually ("Build with Parameters").
// Modules are chosen by COMPOSE_FILE in the .env credential, so compose
// commands here never pass -f.
pipeline {
    agent any

    parameters {
        string(name: 'BRANCH', defaultValue: 'main', description: 'Git branch to deploy')
        booleanParam(name: 'DEPLOY_ENGINE', defaultValue: false,
                     description: 'Restart Postfix, Rspamd and Dovecot even if engine/ did not change')
    }

    options {
        disableConcurrentBuilds()
        timeout(time: 30, unit: 'MINUTES')
    }

    environment {
        COMPOSE = 'docker compose'
    }

    stages {
        stage('Checkout') {
            steps {
                script {
                    env.DEPLOY_BRANCH = params.BRANCH?.trim() ?: 'main'
                    currentBuild.displayName = "#${env.BUILD_NUMBER} — ${env.DEPLOY_BRANCH}"
                }
                git branch: env.DEPLOY_BRANCH,
                    url: 'https://github.com/yusufkocak1/mailforge.git',
                    credentialsId: 'github-token'
                sh 'git log -1 --pretty="Commit: %h %s (%an)"'
            }
        }

        stage('Prepare .env') {
            steps {
                withCredentials([file(credentialsId: 'mailforge-env', variable: 'ENV_FILE')]) {
                    sh 'cp "$ENV_FILE" .env'
                }
                sh 'grep -E "^(COMPOSE_FILE|MODULES)=" .env'
                sh 'docker network inspect proxy >/dev/null 2>&1 || docker network create proxy'
            }
        }

        stage('Tests') {
            parallel {
                stage('Backend + gateway') {
                    steps { sh './ci/maven-verify.sh backend gateway' }
                    post {
                        always {
                            junit allowEmptyResults: true,
                                  testResults: 'backend/target/surefire-reports/*.xml, gateway/target/surefire-reports/*.xml'
                        }
                    }
                }
                stage('Frontend') {
                    steps { sh './ci/node-check.sh frontend' }
                }
                stage('Engine config') {
                    steps { sh './ci/engine-check.sh' }
                }
            }
        }

        // Images are built before anything is restarted: a build error leaves
        // the running containers untouched.
        stage('Build images') {
            // --pull picks up base image security fixes; if Docker Hub refuses
            // (anonymous rate limit, outage) the cached base images are used.
            steps { sh '$COMPOSE build --pull || { echo "pull failed, building from cached base images"; $COMPOSE build; }' }
        }

        stage('Deploy app') {
            steps {
                sh '$COMPOSE up -d --remove-orphans mailforge-postgres mailforge-redis mailforge-backend mailforge-gateway mailforge-frontend mailforge-certbot'
                // mail_reader needs LOGIN and its password for Postfix/Dovecot. Piped
                // through stdin: workspace paths do not exist on the host.
                sh '''
                  until docker exec mailforge-postgres pg_isready -q -U mailforge -d mailforge; do sleep 2; done
                  docker exec -i mailforge-postgres sh -c \
                    'psql -q -v ON_ERROR_STOP=1 -U mailforge -d mailforge -v reader_password="$DB_READER_PASSWORD" -f -' \
                    < db/ensure-reader.sql
                  echo "ok: mail_reader role"
                '''
            }
        }

        // Engine containers carry live mail traffic, so they restart only when
        // engine/ changed, when asked, or when one of them is not running.
        stage('Deploy engine') {
            when {
                anyOf {
                    expression { params.DEPLOY_ENGINE }
                    changeset 'engine/**'
                    expression {
                        sh(returnStatus: true, script: '''
                            for s in $($COMPOSE config --services | grep -E 'postfix|rspamd|dovecot'); do
                              [ -n "$($COMPOSE ps -q --status running "$s")" ] || exit 1
                            done
                        ''') != 0
                    }
                }
            }
            steps {
                sh '$COMPOSE up -d $($COMPOSE config --services | grep -E "postfix|rspamd|dovecot")'
            }
        }

        stage('Smoke test') {
            steps { sh './ci/smoke.sh' }
        }

        stage('Cleanup images') {
            steps { sh 'docker image prune -f' }
        }
    }

    post {
        failure {
            sh '$COMPOSE ps || true'
            sh '$COMPOSE logs --tail=100 mailforge-backend mailforge-gateway mailforge-postfix || true'
        }
        cleanup {
            sh 'rm -f .env'
        }
    }
}
