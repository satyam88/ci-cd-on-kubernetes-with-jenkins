// Training Jenkinsfile template

pipeline {
    agent any

    triggers {
        githubPush()
    }

    parameters {
        string(name: 'IMAGE_TAG',
               defaultValue: '',
               description: 'Required only for preprod/prod')
    }

    options {
        buildDiscarder(logRotator(numToKeepStr: '30'))
        timestamps()
    }

    tools {
        maven 'maven_3.9.16'
    }

    environment {
        AWS_ACCOUNT_ID = "279078306727"
        REGION = "ap-south-1"
        REPOSITORY = "mshopping"
        ECR_URL = "${AWS_ACCOUNT_ID}.dkr.ecr.${REGION}.amazonaws.com"
        DEV_IMAGE_TAG = "dev-mshopping-v1.${BUILD_NUMBER}"
    }

    stages {

        stage('Build & Deploy DEV') {
            when { branch 'dev' }
            stages {

                stage('Build') {
                    steps {
                        sh 'mvn clean package'
                    }
                }

                stage('Docker Build') {
                    steps {
                        sh 'docker build -t ${ECR_URL}/${REPOSITORY}:${DEV_IMAGE_TAG} .'
                    }
                }

                stage('Push Image') {
                    steps {
                        withDockerRegistry([credentialsId: 'ecr:ap-south-1:ecr-credentials', url: "https://${ECR_URL}"]) {
                            sh 'docker push ${ECR_URL}/${REPOSITORY}:${DEV_IMAGE_TAG}'
                        }
                    }
                }

                stage('Deploy DEV') {
                    steps {
                        sh '''
                        kubectl set image deployment/dev-mshopping-mshopping-deployment mshopping=${ECR_URL}/${REPOSITORY}:${DEV_IMAGE_TAG} -n dev-mshopping
                        kubectl rollout status deployment/dev-mshopping-mshopping-deployment -n dev-mshopping --timeout=300s
                        '''
                    }
                }

                stage('Restart if ConfigMap Changed') {
                    steps {
                        script {
                            def changed = sh(script: "git diff --name-only HEAD^ HEAD | grep -q 'kubernetes/dev/06-configmap.yaml'", returnStatus: true)
                            if (changed == 0) {
                                sh 'kubectl rollout restart deployment/dev-mshopping-mshopping-deployment -n dev-mshopping'
                            }
                        }
                    }
                }
            }
        }

        stage('Deploy PREPROD') {
            when { branch 'preprod' }
            steps {
                script {
                    if (!params.IMAGE_TAG?.trim()) {
                        error("IMAGE_TAG is mandatory")
                    }

                    def target = params.IMAGE_TAG.replace("dev-","preprod-")

                    withDockerRegistry([credentialsId: 'ecr:ap-south-1:ecr-credentials', url: "https://${ECR_URL}"]) {

                        sh "docker manifest inspect ${ECR_URL}/${REPOSITORY}:${params.IMAGE_TAG}"

                        sh '''
                        docker pull ${ECR_URL}/${REPOSITORY}:${IMAGE_TAG}
                        '''

                        sh "docker tag ${ECR_URL}/${REPOSITORY}:${params.IMAGE_TAG} ${ECR_URL}/${REPOSITORY}:${target}"
                        sh "docker push ${ECR_URL}/${REPOSITORY}:${target}"

                        sh "kubectl set image deployment/preprod-mshopping-mshopping-deployment mshopping=${ECR_URL}/${REPOSITORY}:${target} -n preprod-mshopping"
                        sh "kubectl rollout status deployment/preprod-mshopping-mshopping-deployment -n preprod-mshopping --timeout=300s"
                    }
                }
            }
        }

        stage('Deploy PROD') {
            when { branch 'prod' }
            steps {
                input message: 'Deploy to Production?', ok: 'Deploy'
                script {
                    if (!params.IMAGE_TAG?.trim()) {
                        error("IMAGE_TAG is mandatory")
                    }

                    def target = params.IMAGE_TAG.replace("preprod-","prod-")

                    withDockerRegistry([credentialsId: 'ecr:ap-south-1:ecr-credentials', url: "https://${ECR_URL}"]) {

                        sh "docker manifest inspect ${ECR_URL}/${REPOSITORY}:${params.IMAGE_TAG}"
                        sh "docker pull ${ECR_URL}/${REPOSITORY}:${params.IMAGE_TAG}"
                        sh "docker tag ${ECR_URL}/${REPOSITORY}:${params.IMAGE_TAG} ${ECR_URL}/${REPOSITORY}:${target}"
                        sh "docker push ${ECR_URL}/${REPOSITORY}:${target}"

                        sh "kubectl set image deployment/prod-mshopping-mshopping-deployment mshopping=${ECR_URL}/${REPOSITORY}:${target} -n prod-mshopping"
                        sh "kubectl rollout status deployment/prod-mshopping-mshopping-deployment -n prod-mshopping --timeout=300s"
                    }
                }
            }
        }
    }

    post {
        failure {
            script {
                if (env.BRANCH_NAME == 'dev') {
                    sh 'kubectl rollout undo deployment/dev-mshopping-mshopping-deployment -n dev-mshopping || true'
                }
                if (env.BRANCH_NAME == 'preprod') {
                    sh 'kubectl rollout undo deployment/preprod-mshopping-mshopping-deployment -n preprod-mshopping || true'
                }
                if (env.BRANCH_NAME == 'prod') {
                    sh 'kubectl rollout undo deployment/prod-mshopping-mshopping-deployment -n prod-mshopping || true'
                }
            }
        }

        always {
            sh 'docker image prune -f || true'
        }
    }
}
